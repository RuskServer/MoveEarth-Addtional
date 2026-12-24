package com.ruskserver.lunar.client;

import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.lunar.api.LunarConnectedRenderState;
import com.ruskserver.lunar.api.LunarPositionedModel;
import com.ruskserver.lunar.LunarConfig;
import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.network.ShipPackets;
import com.ruskserver.lunar.ship.Ship;
import com.ruskserver.lunar.ship.ShipGun;
import com.ruskserver.lunar.ship.ShipLayout;
import com.ruskserver.lunar.ship.ShipMotion;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import com.ruskserver.lunar.ship.ShipyardUse;
import com.ruskserver.lunar.ship.ShipRay;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import net.minecraft.client.resources.model.ModelBakery;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = LunarMod.ID, value = Dist.CLIENT)
public final class ShipClient {
    private static final Direction[] FACES = Direction.values();
    private static ClientLevel level;
    private static final Map<Integer, ClientShip> SHIPS = new LinkedHashMap<>();
    static ClientShip walkingShip(int slot) { return SHIPS.get(slot); }
    private static LocalPlayer carriedPlayer;
    private static Vec3 beforeCarry;
    private static Vec3 afterCarry;
    private static boolean gripPressed;
    private static boolean shipAttack;
    private static MiningTarget miningTarget;

    private record MiningTarget(int generation, BlockPos cell) {
        MiningTarget(Aim target) {
            this(target.view().generation(), target.hit().getBlockPos());
        }
    }
    private static ShipPackets.Held held;
    private static double scrollRemainder;

    private record AimingView(int generation, long fromTick, long toTick, float fraction, Ship.Pose pose) {}
    private record Aim(ClientShip ship, AimingView view, BlockHitResult hit) {}

    private record RenderBlock(BlockPos pos, BlockState state,
                               ShipBlockMeshes.Mesh mesh, int hiddenFaces, ModelData hullData) {}
    private record HullRenderCache(ShipLayout layout, long resourceVersion, List<RenderBlock> blocks,
                                   List<BlockPos> fluids, StaticHullVbo staticVbo) {
        void close() {
            if (staticVbo != null) staticVbo.close();
        }
    }

    private static final class StaticHullVbo {
        private VertexBuffer buffer;
        private boolean empty;
        private final int step;
        private final ShipLayout source;

        StaticHullVbo() { this(null,1); }
        StaticHullVbo(ShipLayout source,int step) { this.source=source; this.step=step; }

        void draw(PoseStack stack, RenderType layer, int light, Vec3 cameraPos, List<RenderBlock> blocks) {
            if (empty) return;
            var shader = LunarShaders.shipHull();
            int active = GlStateManager._getActiveTexture();
            int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            int array = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            try {
                if (buffer == null) rebuild(layer, blocks);
                if (empty || buffer == null) return;
                layer.setupRenderState();
                try {
                    var volumeMat = new Matrix4f()
                            .scale(1.0F / ShipLightVolume.SIZE_X, 1.0F / ShipLightVolume.SIZE_Y, 1.0F / ShipLightVolume.SIZE_Z)
                            .translate((float) (cameraPos.x - ShipLightVolume.originX()),
                                    (float) (cameraPos.y - ShipLightVolume.originY()),
                                    (float) (cameraPos.z - ShipLightVolume.originZ()))
                            .mul(stack.last().pose());
                    shader.safeGetUniform("VolumeMat").set(volumeMat);
                    shader.safeGetUniform("HullLight").set((float) (light & 65535), (float) (light >>> 16));
                    shader.safeGetUniform("UseLightVolume").set(ShipLightVolume.isValid() ? 1f : 0f);
                    var modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.last().pose());
                    // The hull uses the unused overlay slot, keeping the lightmap at unit 2.
                    int previous = ShipLightVolume.bind(1);
                    try {
                        buffer.bind();
                        buffer.drawWithShader(modelView, RenderSystem.getProjectionMatrix(), shader);
                    } finally {
                        ShipLightVolume.restore(1, previous);
                    }
                } finally {
                    layer.clearRenderState();
                }
            } finally {
                VertexBuffer.unbind();
                if (vao != 0) GlStateManager._glBindVertexArray(vao);
                GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, array);
                RenderSystem.activeTexture(active);
            }
        }

        private void rebuild(RenderType layer, List<RenderBlock> blocks) {
            var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, layer.format());
            var identity = new PoseStack();
            var position = new Vector3f();
            var normal = new Vector3f();
            if (source!=null) HullShell.emit(source.blocks(),step,builder);
            else for (var entry : blocks) {
                var mesh = entry.mesh();
                if (mesh == null) continue;
                mesh.draw(identity.last(), entry.pos(), builder, 0, entry.hiddenFaces(), position, normal);
            }
            var meshData = builder.build();
            if (meshData == null) {
                empty = true;
                close();
                return;
            }
            empty = false;
            if (buffer == null) buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(meshData);
            VertexBuffer.unbind();
        }

        void close() {
            if (buffer != null) {
                buffer.close();
                buffer = null;
            }
        }
    }

    static final class ClientShip {
        ShipPackets.Frame pending;
        ShipPackets.Frame current;
        Ship.Pose previousPose;
        long previousTick;
        AimingView rendered;
        int renderedAt;
        HullRenderCache renderCache;
        final java.util.Map<Integer,StaticHullVbo> shells=new java.util.HashMap<>();
        long shellVersion=-1;

        void closeMeshes() {
            if(renderCache!=null) renderCache.close();
            renderCache=null;
            shells.values().forEach(StaticHullVbo::close);
            shells.clear();
        }

        StaticHullVbo shell(int step) {
            if(shellVersion!=ShipBlockMeshes.resourceVersion()) {
                closeMeshes();
                shellVersion=ShipBlockMeshes.resourceVersion();
            }
            return shells.computeIfAbsent(step,n->new StaticHullVbo(current.layout(),n));
        }

        AimingView view(float partial) {
            float fraction = Math.clamp(partial, 0, 1);
            long from = previousPose == null ? current.tick() : previousTick;
            Ship.Pose pose = previousPose == null ? current.pose() : previousPose.interpolate(current.pose(), fraction);
            return new AimingView(current.generation(), from, current.tick(), fraction, pose);
        }

        AimingView inputView(Minecraft game) {
            if (rendered != null && rendered.generation() == current.generation()
                && current.tick() - rendered.toTick() <= 2) return rendered;
            return view(game.getTimer().getGameTimeDeltaPartialTick(false));
        }

        HullRenderCache renderCache(Minecraft game) {
            var layout = current.layout();
            long version = ShipBlockMeshes.resourceVersion();
            if (renderCache != null && renderCache.layout() == layout && renderCache.resourceVersion() == version)
                return renderCache;

            var renderer = game.getBlockRenderer();
            var materials = new java.util.IdentityHashMap<BlockState, ShipBlockMeshes.Mesh>();
            for (var state : layout.blocks().values()) {
                if (!materials.containsKey(state)) materials.put(state, ShipBlockMeshes.get(renderer, state, BlockPos.ZERO));
            }
            var blocks = new ArrayList<RenderBlock>();
            var fluids = new ArrayList<BlockPos>();
            for (var entry : layout.blocks().entrySet()) {
                var pos = entry.getKey();
                var state = entry.getValue();
                if (!state.getFluidState().isEmpty()) fluids.add(pos);
                if (state.getRenderShape() == RenderShape.INVISIBLE && !state.hasBlockEntity()) continue;
                var mesh = materials.get(state);
                int hidden = 0;
                if (mesh != null && mesh.fullCube()) {
                    for (Direction side : FACES) {
                        var neighbor = materials.get(layout.getBlockState(pos.relative(side)));
                        if (neighbor != null && neighbor.covers(side.getOpposite())) hidden |= 1 << side.ordinal();
                    }
                    if (!mesh.visible(hidden)) continue;
                }
                if (state.getBlock() instanceof LunarConnectedRenderState connected) {
                    state = connected.lunarRenderState(state, layout, pos);
                    mesh = ShipBlockMeshes.get(renderer, state, pos);
                }
                ModelData hullData = null;
                if (mesh == null && renderer.getBlockModel(state) instanceof com.ruskserver.lunar.api.LunarHullModel connectedModel)
                    hullData = connectedModel.hullModelData(layout, pos, state);
                blocks.add(new RenderBlock(pos, state, mesh, hidden, hullData));
            }
            if (renderCache != null) renderCache.close();
            renderCache = new HullRenderCache(layout, version, List.copyOf(blocks), List.copyOf(fluids), new StaticHullVbo());
            return renderCache;
        }

        public Ship.State state() {
            return current != null && current.pose() != null ? new Ship.State(current.pose(), current.layout()) : null;
        }
    }

    private static Aim aim(Minecraft game, boolean fluid) {
        if (game.player == null) return null;
        updateLevel(game.level);
        Aim closest = null;
        Vec3 eye = game.player.getEyePosition();
        var ray = new ShipRay(game.player, eye, eye.add(game.player.getViewVector(1)
            .scale(game.player.blockInteractionRange())), fluid);
        double distance = game.hitResult != null && game.hitResult.getType() == HitResult.Type.ENTITY
            ? eye.distanceToSqr(game.hitResult.getLocation()) : Double.POSITIVE_INFINITY;
        for (ClientShip ship : SHIPS.values()) {
            if (ship.state() == null) continue;
            var view = ship.inputView(game);
            var hit = ray.hit(ship.current.layout(), view.pose());
            if (hit == null) continue;
            double delta = ray.distanceSquared(view.pose(), hit);
            if (delta < distance - 1e-9 || closest != null && Math.abs(delta - distance) <= 1e-9
                && view.generation() < closest.view().generation()) {
                distance = delta;
                closest = new Aim(ship, view, hit);
            }
        }
        return closest;
    }

    public static BlockHitResult pickHit(Minecraft game) {
        Aim aim = aim(game, false);
        if (aim == null || !aim.ship.current.sameWorld()) return null;
        BlockHitResult local = aim.hit;
        BlockPos origin = aim.ship.current.layout().origin();
        return new BlockHitResult(local.getLocation().add(Vec3.atLowerCornerOf(origin)),
            local.getDirection(), origin.offset(local.getBlockPos()), local.isInside());
    }

    public static com.ruskserver.lunar.api.LunarClient.PlacementAim placementAim(Minecraft game, InteractionHand hand) {
        var aim = aim(game, false);
        if (aim == null || !aim.ship.current.sameWorld()) return null;
        var origin = aim.ship.current.layout().origin();
        var pose = aim.view.pose();
        var hit = aim.hit;
        var backingHit = new BlockHitResult(hit.getLocation().add(Vec3.atLowerCornerOf(origin)), hit.getDirection(),
                origin.offset(hit.getBlockPos()), hit.isInside());
        var look = game.player.getLookAngle();
        var direction = pose.toLocal(look.add(pose.x(), pose.y(), pose.z()));
        var context = ShipyardUse.placementContext(game.level, game.player, hand, game.player.getItemInHand(hand),
                backingHit, direction, game.player.isShiftKeyDown());
        int slot = aim.ship.current.slot();
        return new com.ruskserver.lunar.api.LunarClient.PlacementAim(context, origin, (stored, state) -> {
            var local = stored.subtract(origin);
            if (!ShipyardCircuit.containsLocal(slot, local.offset(-1, -1, -1))
                    || !ShipyardCircuit.containsLocal(slot, local.offset(1, 1, 1))) return false;
            var collision = state.getCollisionShape(game.level, stored);
            var geometry = collision.isEmpty() ? state.getShape(game.level, stored) : collision;
            for (var part : geometry.toAabbs()) {
                var box = part.move(local);
                if (com.ruskserver.lunar.ship.ShipPlacementCollision.worldBlocked(game.level, pose, box, !collision.isEmpty())) return false;
                for (var other : SHIPS.values()) {
                    if (other == aim.ship || other.state() == null) continue;
                    if (com.ruskserver.lunar.ship.ShipPlacementCollision.hullBlocked(other.state(), pose, box)) return false;
                }
            }
            return true;
        });
    }

    private static ShipTransform transform(Ship.Pose pose) {
        var q = pose.rotation();
        return new ShipTransform(new Vec3(pose.x(), pose.y(), pose.z()),
                q.v().x(), q.v().y(), q.v().z(), q.w());
    }

    public static com.ruskserver.lunar.api.LunarClient.RenderFrame renderFrame(BlockPos position, float partial) {
        updateLevel(Minecraft.getInstance().level);
        int slot = ShipyardCircuit.slotAt(position);
        var ship = SHIPS.get(slot);
        if (ship == null || ship.state() == null || !ship.current.sameWorld()) return null;
        var origin = ship.current.layout().origin();
        if (!ShipyardCircuit.containsLocal(slot, position.subtract(origin))) return null;
        var transform = transform(ship.view(partial).pose());
        return new com.ruskserver.lunar.api.LunarClient.RenderFrame(origin, transform, ship.current.layout().bounds());
    }

    public static com.ruskserver.lunar.api.LunarClient.RenderedHull renderedHull(BlockPos anchor, int renderTick) {
        updateLevel(Minecraft.getInstance().level);
        var ship = SHIPS.get(ShipyardCircuit.slotAt(anchor));
        if (ship == null || ship.current == null || !ship.current.sameWorld() || ship.rendered == null
                || ship.renderedAt != renderTick || ship.current.generation() != ship.rendered.generation()
                || !ship.current.layout().origin().equals(anchor)) return null;
        var transform = transform(ship.rendered.pose());
        return new com.ruskserver.lunar.api.LunarClient.RenderedHull(ship.rendered.generation(), transform,
                ship.current.layout().blocks());
    }

    // Display-only ships are intentionally absent from SHIPS, ray casts, collisions and block entities.
    private static final Map<Integer,FarHull> FAR=new java.util.HashMap<>();
    private static final class FarHull {
        final ShipLayout layout;
        final long[] corners;
        final Map<Integer,StaticHullVbo> meshes=new java.util.HashMap<>();
        long version=ShipBlockMeshes.resourceVersion(), tick;
        Ship.Pose previous,pose;
        FarHull(long[] corners) {
            this.corners=corners;
            var cells=new java.util.HashMap<BlockPos,BlockState>();
            for(long point:corners) cells.put(BlockPos.of(point),net.minecraft.world.level.block.Blocks.GRAY_CONCRETE.defaultBlockState());
            layout=ShipLayout.of(cells);
        }
        void close() { meshes.values().forEach(StaticHullVbo::close); meshes.clear(); }
    }

    public static void distant(ShipPackets.Silhouette packet) {
        var active=Minecraft.getInstance().level;
        updateLevel(active);
        if(active==null || !packet.dimension().equals(active.dimension().location())) return;
        var ship=FAR.get(packet.slot());
        if(packet.pose()==null) {
            if(ship!=null) ship.close();
            FAR.remove(packet.slot());
            return;
        }
        if(packet.corners().length>0 && (ship==null || !java.util.Arrays.equals(packet.corners(),ship.corners))) {
            if(ship!=null) ship.close();
            ship=new FarHull(packet.corners());
            FAR.put(packet.slot(),ship);
        }
        if(ship==null) return;
        ship.previous=ship.pose==null?packet.pose():ship.pose;
        ship.pose=packet.pose();
        ship.tick=active.getGameTime();
    }

    private static void drawDistant(RenderLevelStageEvent event,float partial) {
        if(level==null || LunarShaders.shipHull()==null) return;
        var camera=event.getCamera().getPosition();
        var stack=event.getPoseStack();
        var it=FAR.entrySet().iterator();
        while(it.hasNext()) {
            var entry=it.next();
            var hull=entry.getValue();
            long age=level.getGameTime()-hull.tick;
            if(age>120) { hull.close(); it.remove(); continue; }
            if(SHIPS.containsKey(entry.getKey()) || !LunarConfig.hullLod()) continue;
            var pose=hull.previous.interpolate(hull.pose,Math.clamp((age+partial)/4f,0f,1f));
            var bounds=pose.worldBounds(hull.layout.bounds());
            double distance=bounds.distanceToSqr(camera);
            if(distance>Math.pow(LunarConfig.hullCullRange(),2)) continue;
            if(hull.version!=ShipBlockMeshes.resourceVersion()) {
                hull.close();
                hull.version=ShipBlockMeshes.resourceVersion();
            }
            int step=distance>300*300?8:distance>Math.pow(LunarConfig.hullProxyRange(),2)?4:2;
            stack.pushPose();
            try {
                transformShip(stack,pose,camera);
                hull.meshes.computeIfAbsent(step,n->new StaticHullVbo(hull.layout,n))
                        .draw(stack,ShipBlockMeshes.layer(),0xf00000,camera,List.of());
            } finally { stack.popPose(); }
        }
    }

    public static void receive(ShipPackets.Frame frame) {
        ClientLevel active = Minecraft.getInstance().level;
        updateLevel(active);
        if (active == null || !frame.dimension().equals(active.dimension().location())) return;
        ClientShip ship = SHIPS.computeIfAbsent(frame.slot(), ignored -> new ClientShip());
        var basis = ship.pending == null ? ship.current : ship.pending;
        if (basis != null && (basis.generation() > frame.generation()
            || basis.generation() == frame.generation() && frame.tick() < basis.tick())) return;
        if (frame.sameWorld() && frame.layout() != null) {
            // Block entity updates may carry a full snapshot whose block states have not changed.
            ShipLayout layout = basis != null && basis.generation() == frame.generation() && basis.layout() != null
                && basis.layout().blocks().equals(frame.layout().blocks())
                ? basis.layout() : frame.layout().withStorage(active, ShipyardCircuit.sameWorldOrigin(active, frame.slot()));
            frame = new ShipPackets.Frame(frame.dimension(), frame.generation(), frame.slot(), frame.tick(), frame.backed(),
                true, frame.pose(), layout, frame.effects(), frame.tiles(), frame.splitPose());
        }
        if (frame.pose() != null && frame.layout() == null) {
            if (basis == null || basis.generation() != frame.generation() || basis.layout() == null) return;
            frame = new ShipPackets.Frame(frame.dimension(), frame.generation(), frame.slot(), frame.tick(),
                frame.backed(), frame.sameWorld(), frame.pose(), basis.layout(), frame.effects(), basis.tiles(), frame.splitPose());
        }
        if (ship.current == null && frame.splitPose() == null && basis != null && basis.generation() == frame.generation()
            && basis.splitPose() != null && frame.pose() != null) {
            frame = new ShipPackets.Frame(frame.dimension(), frame.generation(), frame.slot(), frame.tick(),
                frame.backed(), frame.sameWorld(), frame.pose(), frame.layout(), frame.effects(), frame.tiles(), basis.splitPose());
        }
        ship.pending = frame;
    }

    public static void receive(ShipPackets.Held update) {
        held = update;
        scrollRemainder = 0;
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft game = Minecraft.getInstance();
        if (game.screen != null || game.player == null || !game.player.isCreative()
            || !ShipGun.isGun(game.player.getMainHandItem())) return;
        if (held == null || !held.holding()) return;
        if (event.getScrollDeltaY() == 0) return;
        event.setCanceled(true);
        scrollRemainder += event.getScrollDeltaY();
        int steps = Math.clamp((int) scrollRemainder, -4, 4);
        if (steps != 0) {
            scrollRemainder %= 1;
            PacketDistributor.sendToServer(new ShipPackets.Scroll(held.generation(), (byte) steps));
        }
    }

    private static ClientShip nearest(Vec3 position) {
        ClientShip nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (ClientShip ship : SHIPS.values()) {
            Ship.State shipState = ship.state();
            if (shipState == null) continue;
            double delta = shipState.pose().worldBounds(shipState.layout().bounds()).distanceToSqr(position);
            if (delta < distance) {
                distance = delta;
                nearest = ship;
            }
        }
        return nearest;
    }

    public static Ship.State state(Vec3 position) {
        updateLevel(Minecraft.getInstance().level);
        var ship = nearest(position);
        return ship == null ? null : ship.state();
    }

    public static List<Ship.State> collisionStates(AABB path) {
        updateLevel(Minecraft.getInstance().level);
        var result = new ArrayList<Ship.State>();
        for (ClientShip ship : SHIPS.values()) {
            Ship.State shipState = ship.state();
            if (shipState != null && shipState.pose().worldBounds(shipState.layout().bounds().inflate(2)).intersects(path)) {
                result.add(shipState);
            }
        }
        return result;
    }

    public static Ship.State storageState(BlockPos stored) {
        updateLevel(Minecraft.getInstance().level);
        var ship = SHIPS.get(ShipyardCircuit.slotAt(stored));
        var shipState = ship == null ? null : ship.state();
        return shipState != null && ship.current.sameWorld() && ShipyardCircuit.containsLocal(ship.current.slot(), stored.subtract(shipState.layout().origin()))
            ? shipState : null;
    }

    private static void updateLevel(ClientLevel active) {
        if (level == active) return;
        level = active;
        ShipClientChunks.clear();
        ShipVehiclesClient.clear();
        SHIPS.values().forEach(ship -> {
            ship.closeMeshes();
        });
        SHIPS.clear();
        FAR.values().forEach(FarHull::close);
        FAR.clear();
        ShipLightVolume.clear();
        ShipWalkClient.clear();
        carriedPlayer = null;
        shipAttack = false;
        miningTarget = null;
        held = null;
        scrollRemainder = 0;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre event) {
        Minecraft game = Minecraft.getInstance();
        updateLevel(game.level);
        carriedPlayer = null;
        if (!game.options.keyUse.isDown()) gripPressed = false;
        var transits = new ArrayList<Ship.Transit>();
        var frames = new ArrayList<ShipPackets.Frame>();
        var entries = SHIPS.values().iterator();
        while (entries.hasNext()) {
            ClientShip ship = entries.next();
            ship.previousPose = ship.current == null ? null : ship.current.pose();
            ship.previousTick = ship.current == null ? 0 : ship.current.tick();
            if (ship.pending == null) continue;
            ShipPackets.Frame next = ship.pending;
            ship.pending = null;
            if (ship.current == null || ship.current.generation() != next.generation()) {
                ship.previousPose = next.splitPose();
                ship.previousTick = 0;
                ship.rendered = null;
            }
            if (next.pose() != null && ship.previousPose != null) {
                var previous = new Ship.State(ship.previousPose, next.layout());
                transits.add(new Ship.Transit(previous, new Ship.State(next.pose(), next.layout())));
            }
            if (next.pose()==null || ship.current!=null && ship.current.layout()!=next.layout()) ship.closeMeshes();
            ship.current = next;
            ShipClientChunks.apply(game.level, next);
            frames.add(next);
            if (next.pose() == null) entries.remove();
        }
        ShipVehiclesClient.apply(game.level, frames);
        if (game.player != null && !transits.isEmpty()) {
            beforeCarry = game.player.position();
            if (game.player.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat boat
                && boat.getControllingPassenger() == game.player) ShipMotion.transport(boat, transits);
            ShipMotion.transport(game.player, transits);
            afterCarry = game.player.position();
            if (!beforeCarry.equals(afterCarry)) carriedPlayer = game.player;
        }
    }

    @SubscribeEvent
    public static void finishTick(ClientTickEvent.Post event) {
        ShipClientChunks.endTick(Minecraft.getInstance());
        LocalPlayer player = carriedPlayer;
        carriedPlayer = null;
        if (player == null || player != Minecraft.getInstance().player) return;
        // Vanilla records the camera interpolation origin after our tick-pre carry.
        // Restore the origin only if vanilla kept the carried position as its start.
        if (!afterCarry.equals(new Vec3(player.xo, player.yo, player.zo))) return;
        player.xo = beforeCarry.x;
        player.yo = beforeCarry.y;
        player.zo = beforeCarry.z;
    }

    static boolean suppressVanillaMining(Minecraft game, boolean attacking) {
        if (!attacking) {
            if (!game.options.keyAttack.isDown() || game.screen != null) {
                shipAttack = false;
                miningTarget = null;
            }
            return false;
        }
        if (shipAttack) return true;
        return game.player != null && !game.player.isSpectator() && aim(game, false) != null;
    }

    @SubscribeEvent
    public static void edit(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.player.isSpectator() || (!event.isAttack() && !event.isUseItem())) return;
        if (event.isAttack() && shipAttack) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (game.player.isCreative() && event.isUseItem() && ShipGun.isGun(game.player.getMainHandItem())) {
            event.setCanceled(true);
            if (event.getHand() == InteractionHand.MAIN_HAND && !gripPressed) {
                gripPressed = true;
                var target = held != null && held.holding() ? findHeld() : gripTarget(game);
                if (target != null) PacketDistributor.sendToServer(new ShipPackets.Grip(target.current.generation()));
            }
            return;
        }
        Aim aimed = aim(game, event.isUseItem() && ShipyardUse.targetsFluid(game.player));
        if (aimed == null) return;
        var current = aimed.ship.current;
        var hit = aimed.hit;
        boolean interaction = current.sameWorld() && event.isUseItem();
        boolean use = current.backed() && event.isUseItem() && !game.player.isShiftKeyDown()
            && ShipyardUse.canUse(current.layout().blocks().get(hit.getBlockPos()));
        if (!interaction && !use && ((!current.backed() && !game.player.isCreative())
            || (event.isUseItem() && !(current.backed() ? ShipyardUse.canPlace(game.player.getMainHandItem(), game.player)
                : ShipLayout.Material.held(game.player.getMainHandItem()) != null)))) return;
        ShipPackets.Action action = interaction ? ShipPackets.Action.INTERACT : use ? ShipPackets.Action.USE
            : event.isUseItem() ? ShipPackets.Action.PLACE : ShipPackets.Action.BREAK;
        if (action == ShipPackets.Action.BREAK) {
            shipAttack = true;
            miningTarget = new MiningTarget(aimed);
        }
        event.setCanceled(true);
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            if (action != ShipPackets.Action.BREAK || game.player.isCreative()) sendEdit(action, aimed.hit, aimed.view);
        } else {
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void mine(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || !game.player.isAlive() || !game.player.getAbilities().mayBuild || game.player.isCreative() || game.player.isSpectator()
            || game.screen != null || !game.mouseHandler.isMouseGrabbed() || !game.options.keyAttack.isDown()) return;
        Aim aimed = aim(game, false);
        if (aimed == null || !aimed.ship.current.backed()) return;
        var target = new MiningTarget(aimed);
        if (miningTarget == null) {
            shipAttack = true;
            miningTarget = target;
        }
        if (target.equals(miningTarget)) sendEdit(ShipPackets.Action.BREAK, aimed.hit, aimed.view);
    }

    private static ClientShip findHeld() {
        return SHIPS.values().stream().filter(ship -> ship.current != null && ship.current.generation() == held.generation())
            .findFirst().orElse(null);
    }

    private static ClientShip gripTarget(Minecraft game) {
        ClientShip closest = null;
        double distance = Double.POSITIVE_INFINITY;
        Vec3 eye = game.player.getEyePosition();
        for (ClientShip ship : SHIPS.values()) {
            if (ship.state() == null) continue;
            var pose = ship.inputView(game).pose();
            var hit = ship.current.layout().target(game.player, pose, 1, ShipGun.MAX_DISTANCE);
            if (hit == null) continue;
            Vec3 local = hit.getLocation();
            double delta = eye.distanceToSqr(pose.toWorld(local.x, local.y, local.z));
            if (delta < distance) {
                distance = delta;
                closest = ship;
            }
        }
        return closest;
    }

    private static void sendEdit(ShipPackets.Action action, BlockHitResult hit, AimingView view) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        // Clicks can arrive before the next movement packet after the mouse turns.
        player.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(
            player.getYRot(), player.getXRot(), player.onGround()));
        PacketDistributor.sendToServer(new ShipPackets.Edit(view.generation(), action,
            hit.getBlockPos(), hit.getDirection(), view.fromTick(), view.toTick(), view.fraction()));
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        updateLevel(Minecraft.getInstance().level);
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ShipBlockMeshes.beginRenderPass();
        for (ClientShip ship : SHIPS.values()) {
            if (ship.state() != null) {
                ship.rendered = ship.view(partial);
                ship.renderedAt = event.getRenderTick();
            }
        }
        Minecraft game = Minecraft.getInstance();
        if (game.level != null && !SHIPS.isEmpty()) {
            ShipLightVolume.update(game.level, event.getCamera().getPosition(), game.level.getGameTime());
        }
        drawDistant(event,partial);
        var aim = game.player == null ? null : aim(game, ShipyardUse.targetsFluid(game.player));
        // Opaque hulls of every ship first, then translucent parts (glass, fluids) of every ship.
        // Translucent entity render types write depth, so flushing one ship's glass before another
        // ship's hull is drawn would depth-reject that hull and make it invisible through the glass.
        for (ClientShip ship : SHIPS.values()) {
            if (ship.state() != null) drawShip(event, ship, partial, aim, false);
        }
        for (ClientShip ship : SHIPS.values()) {
            if (ship.state() != null) drawShip(event, ship, partial, aim, true);
        }
    }

    private static void drawShip(RenderLevelStageEvent event, ClientShip ship, float partial, Aim target, boolean translucentPass) {
        var state = ship.state();
        var current = ship.current;
        var aiming = ship.rendered;
        Ship.Pose shipState = aiming.pose();
        var hullBounds = shipState.worldBounds(state.layout().bounds().inflate(.5));
        if (!event.getFrustum().isVisible(hullBounds)) return;

        Minecraft game = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        var tier = HullLod.tier(hullBounds.distanceToSqr(camera), LunarConfig.hullFullRange(),
                LunarConfig.hullProxyRange(), LunarConfig.hullCullRange(), LunarConfig.hullLod());
        if (tier == HullLod.Tier.CULLED) return;
        boolean shell=tier!=HullLod.Tier.FULL && LunarShaders.shipHull()!=null;
        if(shell && translucentPass) return;

        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        transformShip(stack, shipState, camera);
        var renderer = game.getBlockRenderer();
        var buffers = game.renderBuffers().bufferSource();
        int light = hullLight(shipState);
        var batchTypes = new LinkedHashSet<RenderType>();
        if (shell) {
            int step=tier==HullLod.Tier.REDUCED ? 2 : hullBounds.distanceToSqr(camera)>300*300 ? 8 : 4;
            ship.shell(step).draw(stack,ShipBlockMeshes.layer(),light,camera,List.of());
            stack.popPose();
            return;
        }
        var hull = ship.renderCache(game);
        drawHull(game, current, hull, stack, buffers, partial, light, batchTypes, false, translucentPass, tier);
        for (ShipPackets.Falling falling : current.effects().falling()) {
            var block = falling.block();
            var layers = renderer.getBlockModel(block).getRenderTypes(block, RandomSource.create(42), ModelData.EMPTY);
            if (layers.asList().stream().anyMatch(type -> type == RenderType.translucent()) != translucentPass) continue;
            stack.pushPose();
            Vec3 pos = falling.position();
            stack.translate(pos.x - .5, pos.y, pos.z - .5);
            for (RenderType layer : layers) {
                batchTypes.add(RenderTypeHelper.getEntityRenderType(layer, false));
            }
            renderer.renderSingleBlock(block, stack, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            stack.popPose();
        }
        batchTypes.forEach(buffers::endBatch);
        if (current.sameWorld()) buffers.endBatch();
        if (!translucentPass && !current.effects().cracks().isEmpty()) {
            var view = ShipFluidRenderer.shipView(level, state.layout(), shipState);
            var cracks = game.renderBuffers().crumblingBufferSource();
            for (var entry : current.effects().cracks().entrySet()) {
                BlockPos pos = entry.getKey();
                var type = ModelBakery.DESTROY_TYPES.get(entry.getValue());
                stack.pushPose();
                stack.translate(pos.getX(), pos.getY(), pos.getZ());
                renderer.renderBreakingTexture(state.layout().getBlockState(pos), pos, view, stack,
                    new SheetedDecalTextureGenerator(cracks.getBuffer(type), stack.last(), 1), ModelData.EMPTY);
                stack.popPose();
                cracks.endBatch(type);
            }
        }
        if (current.sameWorld()) ShipFluidRenderer.render(game, shipState, state.layout(), hull.fluids(), stack, buffers, translucentPass);
        if (!translucentPass && game.player != null && !game.options.hideGui && !game.player.isSpectator() && target != null && target.ship == ship) {
            var hit = target.hit;
            var lines = RenderType.lines();
            var origin = state.layout().origin();
            var bounds = current.sameWorld() ? com.ruskserver.lunar.api.LunarClient.selectionBounds(
                    origin.offset(hit.getBlockPos())) : null;
            if (bounds != null) {
                LevelRenderer.renderLineBox(stack, buffers.getBuffer(lines),
                        bounds.move(-origin.getX(), -origin.getY(), -origin.getZ()).inflate(.002), 0, 0, 0, .4f);
            } else {
                LevelRenderer.renderVoxelShape(stack, buffers.getBuffer(lines),
                    state.layout().outline(hit.getBlockPos(), game.player, shipState),
                    hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ(),
                    .08f, .08f, .08f, .65f, false);
            }
            buffers.endBatch(lines);
        }
        stack.popPose();
    }
    public static void drawShadowHulls(Camera camera, Frustum frustum, PoseStack stack,
                                       MultiBufferSource.BufferSource buffers) {
        Minecraft game = Minecraft.getInstance();
        updateLevel(game.level);
        if (level == null || frustum == null || SHIPS.isEmpty()) return;
        ShipBlockMeshes.beginRenderPass();
        float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
        double shadowRange = LunarConfig.hullShadowRange();
        double shadowRangeSqr = shadowRange * shadowRange;
        for (ClientShip ship : SHIPS.values()) {
            var state = ship.state();
            if (state == null) continue;
            var pose = ship.view(partial).pose();
            var bounds = pose.worldBounds(state.layout().bounds().inflate(.5));
            if (!frustum.isVisible(bounds)) continue;
            double distanceSqr = bounds.distanceToSqr(camera.getPosition());
            if (shadowRange<=0 || distanceSqr > shadowRangeSqr) continue;
            var tier = HullLod.tier(distanceSqr, LunarConfig.hullFullRange(),
                    LunarConfig.hullProxyRange(), LunarConfig.hullCullRange(), LunarConfig.hullLod());
            if (tier==HullLod.Tier.CULLED) continue;
            stack.pushPose();
            transformShip(stack, pose, camera.getPosition());
            drawHull(game, ship.current, ship.renderCache(game), stack, buffers, partial, hullLight(pose), Set.of(), true, false, tier);
            stack.popPose();
        }
    }

    private static void transformShip(PoseStack stack, Ship.Pose pose, Vec3 camera) {
        stack.translate(pose.x() - camera.x, pose.y() - camera.y, pose.z() - camera.z);
        var q = pose.rotation();
        stack.mulPose(new org.joml.Quaternionf((float) q.v().x(), (float) q.v().y(), (float) q.v().z(), (float) q.w()));
    }

    private static int hullLight(Ship.Pose pose) {
        Vec3 center = pose.toWorld(Ship.WIDTH / 2.0, .5, Ship.LENGTH / 2.0);
        return LevelRenderer.getLightColor(level, BlockPos.containing(center.add(0, 1, 0)));
    }

    private static void drawHull(Minecraft game, ShipPackets.Frame current, HullRenderCache hull, PoseStack stack,
                                 MultiBufferSource.BufferSource buffers, float partial, int light,
                                 Set<RenderType> batchTypes, boolean shadow, boolean translucentPass, HullLod.Tier tier) {
        var renderer = game.getBlockRenderer();
        var position = new Vector3f();
        var normal = new Vector3f();
        var layer = ShipBlockMeshes.layer();
        boolean cached = !shadow && !translucentPass && hull.staticVbo() != null && LunarShaders.shipHull() != null;
        if (cached) {
            hull.staticVbo().draw(stack, layer, light, game.gameRenderer.getMainCamera().getPosition(), hull.blocks());
        }
        for (var entry : hull.blocks()) {
            BlockPos pos = entry.pos();
            var block = entry.state();
            var shape = block.getRenderShape();
            if (shadow && shape != RenderShape.MODEL) continue;
            var mesh = entry.mesh();
            if (mesh != null) {
                if (translucentPass) continue;
                if (tier == HullLod.Tier.FULL) mesh.markSpritesVisible();
                if (!cached) {
                    if (!shadow) batchTypes.add(layer);
                    mesh.draw(stack.last(), pos, buffers.getBuffer(layer), light, entry.hiddenFaces(), position, normal);
                }
                continue;
            }

            stack.pushPose();
            stack.translate(pos.getX(), pos.getY(), pos.getZ());
            boolean entityRendered = !shadow && !translucentPass && current.sameWorld()
                && ShipClientChunks.render(game, current.slot(), pos, partial, stack, buffers, light);
            if ((entityRendered && shape != RenderShape.MODEL) || shape == RenderShape.INVISIBLE) {
                stack.popPose();
                continue;
            }
            if (shape != RenderShape.MODEL && translucentPass) {
                stack.popPose();
                continue;
            }

            ModelData modelData = entry.hullData() != null ? entry.hullData() : ShipClientChunks.modelData(level, current.slot(), pos);
            if (shape == RenderShape.MODEL) {
                var model = renderer.getBlockModel(block);
                if (model instanceof LunarPositionedModel positioned) {
                    modelData = positioned.lunarModelData(positioned.lunarModelVariant(pos));
                }
                var layers = model.getRenderTypes(block, RandomSource.create(42), modelData);
                if (layers.asList().stream().anyMatch(type -> type == RenderType.translucent()) != translucentPass) {
                    stack.popPose();
                    continue;
                }
                if (shadow && layers.asList().stream().anyMatch(type -> !ShipBlockMeshes.opaque(type))) {
                    stack.popPose();
                    continue;
                }
                if (!shadow) {
                    for (RenderType modelLayer : layers) batchTypes.add(RenderTypeHelper.getEntityRenderType(modelLayer, false));
                }
            } else if (block.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) {
                stack.translate(.5, .5, .5);
                stack.mulPose(Axis.YP.rotationDegrees(180 - block.getValue(
                    net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot()));
                stack.translate(-.5, -.5, -.5);
            }
            var transform = com.ruskserver.lunar.api.LunarClient.blockTransform(block.getBlock());
            if (transform != null && current.sameWorld()) {
                transform.apply(stack, current.layout().origin(), current.generation(), pos, block, current.layout().blocks());
            }
            renderer.renderSingleBlock(block, stack, buffers, light, OverlayTexture.NO_OVERLAY, modelData, null);
            stack.popPose();
        }
    }

}
