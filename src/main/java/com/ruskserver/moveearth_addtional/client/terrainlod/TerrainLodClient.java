package com.ruskserver.moveearth_addtional.client.terrainlod;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainCell;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainLodConfig;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainLodMath;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainLodMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;

/**
 * B3+B4 client side: cell cache, region mesh builder with distance LOD, static VBOs and the
 * render hook. Meshes are rebuilt only when cell data arrives or the LOD band changes.
 */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class TerrainLodClient {
    private static final int MAX_REMESHES_PER_FRAME = 2;
    /** Half diagonal of a 128-block region, used for conservative overlap tests. */
    private static final double REGION_HALF_DIAGONAL = TerrainLodMath.REGION_CELLS * TerrainCell.CELL * 0.5 * Math.sqrt(2.0);
    /** Impostors render slightly below the sampled surface so vanilla terrain wins overlapping depths. */
    private static final float SUNK_OFFSET = -0.0625f;

    private static final class Region {
        final long[] cells = new long[TerrainLodMath.REGION_CELLS * TerrainLodMath.REGION_CELLS];
        int present;
        VertexBuffer vbo;
        int lod = -1;
        boolean dirty = true;
        CompletableFuture<int[]> job;
    }

    private static final Map<ResourceLocation, Map<Long, Region>> DIMENSIONS = new HashMap<>();
    private static ResourceLocation currentDimension;

    private TerrainLodClient() {}

    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(
            r->Thread.ofPlatform().daemon().name("MoveEarth terrain mesh").unstarted(r));
    private static final AtomicInteger JOBS=new AtomicInteger();

    public static void accept(ResourceLocation dimension,int chunkX,int chunkZ,long[] cells) {
        var level=Minecraft.getInstance().level;
        if(level==null || !dimension.equals(level.dimension().location())) return;
        if(!dimension.equals(currentDimension)) {
            closeAll();
            currentDimension=dimension;
        }
        var regions=DIMENSIONS.computeIfAbsent(dimension,k->new HashMap<>());
        int x=chunkX*4,z=chunkZ*4;
        long key=TerrainLodMath.regionKey(x,z);
        Region region=regions.get(key);
        boolean changed=false;
        for(int i=0;i<16;i++) {
            if(region==null) {
                if(cells[i]==0) continue;
                region=new Region();
                regions.put(key,region);
            }
            int index=TerrainLodMath.regionIndex(x+i%4,z+i/4);
            if(region.cells[index]==cells[i]) continue;
            if(region.cells[index]==0) region.present++;
            if(cells[i]==0) region.present--;
            region.cells[index]=cells[i];
            changed=true;
        }
        if(!changed) return;
        region.dirty=true;
        if(region.present==0) {
            if(region.vbo!=null) region.vbo.close();
            regions.remove(key);
        }
        for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
            if(Math.abs(dx)+Math.abs(dz)!=1) continue;
            var other=regions.get(TerrainLodMath.regionKey(x+dx*4,z+dz*4));
            if(other!=null) other.dirty=true;
        }
    }

    private static long lookupCell(int cellX, int cellZ) {
        var regions = DIMENSIONS.get(currentDimension);
        if (regions == null) return 0;
        var region = regions.get(TerrainLodMath.regionKey(cellX, cellZ));
        if (region == null) return 0;
        return region.cells[TerrainLodMath.regionIndex(cellX, cellZ)];
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;

        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        ResourceLocation dimension = game.level.dimension().location();
        if (!dimension.equals(currentDimension)) {
            closeAll();
            currentDimension = dimension;
        }
        var regions = DIMENSIONS.get(dimension);
        if (regions == null || regions.isEmpty()) return;
        var center=game.player.position();
        regions.entrySet().removeIf(entry->{
            if(regionDistanceSqr(entry.getKey(),center)<2400*2400) return false;
            if(entry.getValue().vbo!=null) entry.getValue().vbo.close();
            return true;
        });
        if(!TerrainLodConfig.clientEnabled()) return;
        var shader = TerrainLodShader.terrainLod();
        if (shader == null) return;
        Vec3 camera = event.getCamera().getPosition();
        double fineSqr = (double) TerrainLodConfig.fineRange() * TerrainLodConfig.fineRange();
        double drawRange = TerrainLodConfig.drawRange();
        // Vanilla terrain already covers the near range. A region is skipped only when it lies fully
        // inside that coverage; straddling regions are drawn slightly sunk so vanilla wins the depth
        // test in the overlap ring instead of z-fighting.
        double vanilla = Math.max(0, game.options.getEffectiveRenderDistance() * 16 - 16);
        double halfDiag = REGION_HALF_DIAGONAL;
        int remeshes = 0;
        int uploads = 0;
        for (var entry : regions.entrySet()) {
            long key = entry.getKey();
            Region region = entry.getValue();
            if(region.job!=null && region.job.isDone() && uploads<MAX_REMESHES_PER_FRAME) {
                var task=region.job;
                region.job=null;
                if(task.isCompletedExceptionally()) Moveearth_addtional.LOGGER.warn("Distant terrain mesh failed for {}",key);
                else upload(region,task.join());
                uploads++;
            }
            double dist = Math.sqrt(regionDistanceSqr(key, camera));
            if (dist - halfDiag > drawRange || dist + halfDiag < vanilla) continue;
            int desired = dist * dist <= fineSqr ? 0 : 1;
            if (region.lod != desired) {
                region.lod = desired;
                region.dirty = true;
            }
            if (region.dirty && region.job==null && JOBS.get()<4 && region.present > 0 && remeshes < MAX_REMESHES_PER_FRAME) {
                rebuild(region, TerrainLodMath.regionX(key), TerrainLodMath.regionZ(key));
                remeshes++;
            }
        }
        // Extract side planes from the actual view, without the vanilla far clip.
        shader.safeGetUniform("LodRange").set((float)vanilla,(float)drawRange);
        var frustum = new org.joml.FrustumIntersection(new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()));

        Matrix4f baseModelView = new Matrix4f(event.getModelViewMatrix());
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        float daylight=Math.clamp(1f-game.level.getSkyDarken()/11f,0f,1f);
        shader.safeGetUniform("FluidTime").set(((game.level.getGameTime()%24000L)+event.getPartialTick().getGameTimeDeltaPartialTick(false))*.05f);
        shader.safeGetUniform("SkyTint").set(.23f+.77f*daylight,.26f+.74f*daylight,.34f+.66f*daylight);
        boolean depth=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
        int func=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_DEPTH_FUNC);
        boolean write=org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        boolean cull=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
        RenderSystem.disableCull();
        try {
            for (var entry : regions.entrySet()) {
                long key = entry.getKey();
                Region region = entry.getValue();
                if (region.vbo == null) continue;
                double dist = Math.sqrt(regionDistanceSqr(key, camera));
                if (dist - halfDiag > drawRange || dist + halfDiag < vanilla) continue;
                int rx = TerrainLodMath.regionX(key);
                int rz = TerrainLodMath.regionZ(key);
                float ox=(float)(rx*128.0-camera.x);
                float oy=(float)(SUNK_OFFSET-camera.y);
                float oz=(float)(rz*128.0-camera.z);
                if(frustum.intersectAab(ox,oy-64,oz,ox+128,oy+321,oz+128,15)>=0) continue;
                long mask=loadedChunks(game,rx,rz);
                if(mask==-1L) continue;
                shader.safeGetUniform("LoadedLow").set((int)mask);
                shader.safeGetUniform("LoadedHigh").set((int)(mask>>>32));
                shader.safeGetUniform("RegionOffset").set(ox, oy, oz);
                var modelView = new Matrix4f(baseModelView).translate(ox, oy, oz);
                region.vbo.bind();
                region.vbo.drawWithShader(modelView, projection, shader);
                VertexBuffer.unbind();
            }
        } finally {
            VertexBuffer.unbind();
            if(cull) RenderSystem.enableCull();
            RenderSystem.depthMask(write);
            RenderSystem.depthFunc(func);
            if(!depth) RenderSystem.disableDepthTest();
        }
    }

    private static long loadedChunks(Minecraft game,int rx,int rz) {
        // ClientLevel.hasChunk always returns true. Query the actual cache without empty placeholders.
        var chunks=game.level.getChunkSource();
        var center=game.player.chunkPosition();
        int reach=game.options.getEffectiveRenderDistance()+4;
        if(Math.abs(rx*8+3.5-center.x)>reach+3.5 || Math.abs(rz*8+3.5-center.z)>reach+3.5) return 0;
        long mask=0;
        for(int i=0;i<64;i++) {
            if(chunks.getChunk(rx*8+(i&7),rz*8+(i>>3),
                    net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false)!=null) mask |= 1L<<i;
        }
        return mask;
    }

    private static double regionDistanceSqr(long regionKey, Vec3 camera) {
        int rx = TerrainLodMath.regionX(regionKey);
        int rz = TerrainLodMath.regionZ(regionKey);
        double cx = (rx + 0.5) * TerrainLodMath.REGION_CELLS * TerrainCell.CELL;
        double cz = (rz + 0.5) * TerrainLodMath.REGION_CELLS * TerrainCell.CELL;
        double dx = cx - camera.x;
        double dz = cz - camera.z;
        return dx * dx + dz * dz;
    }

    private static void rebuild(Region region, int rx, int rz) {
        // Copy a two-cell halo so both mesh resolutions use immutable neighbors.
        long[] snapshot=new long[36*36];
        for(int z=0;z<36;z++) for(int x=0;x<36;x++)
            snapshot[z*36+x]=lookupCell(rx*32+x-2,rz*32+z-2);
        int lod=region.lod;
        region.dirty=false;
        JOBS.incrementAndGet();
        region.job=CompletableFuture.supplyAsync(()->{
            try {
                var vertices=new it.unimi.dsi.fastutil.ints.IntArrayList();
                TerrainLodMesh.emit((x,z)->snapshot[(z+2)*36+x+2],0,0,lod,
                        new TerrainLodMesh.QuadSink() {
                    private int kind;
                    @Override public void material(int value) { kind=value; }
                    @Override public void quad(float x0,float y0,float z0,float x1,float y1,float z1,
                            float x2,float y2,float z2,float x3,float y3,float z3,int r,int g,int b) {
                    int color=((255-kind)<<24)|(r<<16)|(g<<8)|b;
                    vertex(vertices,x0,y0,z0,color); vertex(vertices,x1,y1,z1,color);
                    vertex(vertices,x2,y2,z2,color); vertex(vertices,x3,y3,z3,color);
                    }
                });
                return vertices.toIntArray();
            } finally { JOBS.decrementAndGet(); }
        },WORKER);
    }

    private static void vertex(it.unimi.dsi.fastutil.ints.IntArrayList out,float x,float y,float z,int color) {
        out.add((int)x | ((int)z<<8) | ((int)y<<16));
        out.add(color);
    }

    private static void upload(Region region,int[] data) {
        if(data.length==0) {
            if(region.vbo!=null) region.vbo.close();
            region.vbo=null;
            return;
        }
        var builder=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        for(int i=0;i<data.length;i+=2) {
            int p=data[i];
            builder.addVertex(p&255,p>>16,(p>>8)&255).setColor(data[i+1]);
        }
        if(region.vbo==null) region.vbo=new VertexBuffer(VertexBuffer.Usage.STATIC);
        region.vbo.bind();
        try { region.vbo.upload(builder.buildOrThrow()); }
        finally { VertexBuffer.unbind(); }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        closeAll();
        currentDimension = null;
    }

    private static void closeAll() {
        for (var regions : DIMENSIONS.values()) {
            for (var region : regions.values()) {
                if (region.vbo != null) region.vbo.close();
            }
        }
        DIMENSIONS.clear();
    }
}
