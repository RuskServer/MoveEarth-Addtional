package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.ruskserver.moveearth_addtional.client.VehicleRenderFrame;
import com.ruskserver.moveearth_addtional.client.flight.FlightMotion;
import com.ruskserver.moveearth_addtional.client.flight.FlightResponse;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.flight.FlightVisualPackets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import com.ruskserver.moveearth_addtional.flight.ThrusterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightExhaustRenderer {
    private static final int MAX_VISIBLE_JETS = 384;
    private static final double MAX_DISTANCE = 96;
    private static final long BLEND_MS = 160;
    private static final long STALE_MS = 400;
    private static final long FADE_MS = 250;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final Map<BlockPos, Hull> HULLS = new LinkedHashMap<>();
    private record Burst(int generation, long tick, Map<BlockPos,Motion> outlets) {}
    private static final Map<BlockPos,Burst> BURSTS = new HashMap<>();
    private static ClientLevel activeLevel;

    public static void launch(FlightVisualPackets.Launch event) {
        var packet = event.nozzles().exhaust();
        changeLevel(Minecraft.getInstance().level);
        if (activeLevel==null || !activeLevel.dimension().location().equals(packet.dimension())) return;
        FlightMotion.launch(event.seat());
        if (packet.jets().isEmpty()) return;
        var outlets = new HashMap<BlockPos,Motion>();
        for (var jet : packet.jets())
            outlets.put(jet.cell(),new Motion(jet,0,0,new GroundWash.Contact(),new ExhaustTrail()));
        BURSTS.put(packet.anchor(),new Burst(event.nozzles().generation(),activeLevel.getGameTime(),outlets));
    }

    private static ShaderInstance shader;
    private static final RenderType EXHAUST = RenderType.create("moveearth_flight_exhaust",
            DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 4096, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private static final RenderType VAPOR = RenderType.create("moveearth_flight_vapor",
            DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 65536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    // Keep mixed fleets in two batches even if their jets alternate in packet order.
    private static final net.minecraft.client.renderer.MultiBufferSource.BufferSource VAPOR_BUFFERS =
            net.minecraft.client.renderer.MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(65536));

    private record Motion(FlightVisualPackets.Jet jet, double start, double target, GroundWash.Contact contact, ExhaustTrail trail) {
        double at(double blend) { return start + (target - start) * blend; }
    }

    private record Hull(int generation, long received, boolean boosting, Map<BlockPos, Motion> jets) {
        double blend(long now) { return Math.clamp((now - received) / (double) BLEND_MS, 0, 1); }
        double fade(long now) { return 1 - Math.clamp((now - received - STALE_MS) / (double) FADE_MS, 0, 1); }
    }

    private FlightExhaustRenderer() {}

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "flight_exhaust");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.PARTICLE),
                    loaded -> shader = loaded);
        }
    }

    public static void update(FlightVisualPackets.Exhaust packet) {
        update(packet, -1);
    }

    public static void update(FlightVisualPackets.HullExhaust packet) {
        update(packet.exhaust(), packet.generation());
    }

    private static void update(FlightVisualPackets.Exhaust packet, int generation) {
        var level = Minecraft.getInstance().level;
        changeLevel(level);
        if (level == null || !level.dimension().location().equals(packet.dimension())) return;
        com.ruskserver.moveearth_addtional.client.flight.FlightSounds.exhaust(packet, generation);
        if (!packet.jets().isEmpty()) PressureEffects.track(activeLevel,packet.anchor(),generation);
        long now = Util.getMillis();
        var previous = HULLS.get(packet.anchor());
        if (previous != null && previous.generation() != generation) previous = null;
        double blend = previous == null ? 1 : previous.blend(now);
        double fade = previous == null ? 0 : previous.fade(now);
        var jets = new HashMap<BlockPos, Motion>();
        for (var jet : packet.jets()) {
            var old = previous == null ? null : previous.jets().get(jet.cell());
            double start = old == null || old.jet().exhaust() != jet.exhaust() ? 0 : old.at(blend) * fade;
            jets.put(jet.cell(), new Motion(jet, start, jet.output() / 255.0, start>0 ? old.contact() : new GroundWash.Contact(),
                    start>0 ? old.trail() : new ExhaustTrail()));
        }
        if (previous != null) {
            for (var old : previous.jets().values()) {
                double start = old.at(blend) * fade;
                if (start > .01) jets.putIfAbsent(old.jet().cell(), new Motion(old.jet(), start, 0, old.contact(),old.trail()));
            }
        }
        if (jets.isEmpty()) HULLS.remove(packet.anchor());
        else HULLS.put(packet.anchor(), new Hull(generation, now, packet.jets().stream().anyMatch(FlightVisualPackets.Jet::rocket), jets));
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        changeLevel(null);
    }

    private static void changeLevel(ClientLevel next) {
        if (activeLevel == next) return;
        HULLS.clear();
        PressureEffects.level(next);
        BURSTS.clear();
        BreakupTrail.changeLevel(next);
        GroundWash.clear();
        ExhaustTrail.clear();
        BoostTrail.clear();
        activeLevel = next;
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || shader == null) return;
        var game = Minecraft.getInstance();
        changeLevel(game.level);
        if (activeLevel == null || game.player==null) return;
        GroundWash.begin(activeLevel.getGameTime());
        ExhaustTrail.begin(activeLevel.getGameTime(),game.options.particles().get());
        double time=(double)activeLevel.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        BoostTrail.begin(time,game.options.particles().get());
        var right=new Vec3(event.getCamera().getLeftVector()).scale(-1);
        var up=new Vec3(event.getCamera().getUpVector());
        long now = Util.getMillis();
        HULLS.values().removeIf(hull -> now - hull.received() >= STALE_MS + FADE_MS);
        // Launch jets are visual only. Keep them out of sound, fuel and normal throttle interpolation.
        BURSTS.values().removeIf(b -> time-b.tick()>=20);
        for (var entry : BURSTS.entrySet()) {
            var burst=entry.getValue();
            var hull=HULLS.computeIfAbsent(entry.getKey(),k -> new Hull(burst.generation(),now,false,new HashMap<>()));
            if (hull.generation()==burst.generation()) burst.outlets().forEach(hull.jets()::putIfAbsent);
        }
        if (HULLS.isEmpty() && GroundWash.empty() && ExhaustTrail.empty() && BoostTrail.empty() && BreakupTrail.empty() && PressureEffects.empty()) return;
        shader.safeGetUniform("ExhaustTime").set((float) (now % 120000) * .001F);
        Vec3 camera = event.getCamera().getPosition();
        var transform = event.getPoseStack().last().pose();
        var buffers = game.renderBuffers().bufferSource();
        VertexConsumer electric=null, vapor=null;
        int drawn = 0;
        for (var entry : HULLS.entrySet()) {
            var hull = entry.getValue();
            var frame = VehicleRenderFrame.rendered(entry.getKey(), event.getRenderTick());
            if (frame == null || hull.generation() >= 0 && !VehicleRenderFrame.matches(frame, hull.generation())) continue;
            var pose = frame.transform();
            double blend = hull.blend(now), fade = hull.fade(now);
            var burst=BURSTS.get(entry.getKey());
            double pulse=burst!=null && burst.generation()==hull.generation()
                    ? FlightResponse.launchPulse(time-burst.tick()) : 0;
            for (var motion : hull.jets().values()) {
                var jet = motion.jet();
                var state = frame.blocks().get(jet.cell());
                if (state == null || !(jet.rocket() ? state.is(ModBlocks.SHIP_BOOSTER.get())
                        : com.ruskserver.moveearth_addtional.flight.FlightControl.isThruster(state))
                        || state.getValue(BlockStateProperties.FACING) != jet.exhaust()) continue;
                boolean steam = state.getBlock() instanceof com.ruskserver.moveearth_addtional.industry.SteamThrusterBlock;
                double scale = 1;
                BlockPos outlet = jet.cell();
                if (state.getBlock() instanceof ThrusterBlock thruster) {
                    scale = switch(thruster.size()) {
                        case SMALL -> .47;
                        case MEDIUM -> .57;
                        case LARGE -> 1.47;
                    };
                    outlet = outlet.relative(jet.exhaust(), thruster.nozzleOffset());
                    if (thruster.nozzleOffset() != 0) {
                        var nozzle = frame.blocks().get(outlet);
                        if (!ThrusterBlock.isNozzle(nozzle, jet.exhaust())) continue;
                    }
                }
                var outletMotion=pulse>0 ? burst.outlets().get(jet.cell()) : null;
                double flash=outletMotion!=null && outletMotion.jet().exhaust()==jet.exhaust() ? pulse : 0;
                double power = Math.max(flash,motion.at(blend) * fade);
                if (power <= .012) continue;
                var localAxis = Vec3.atLowerCornerOf(jet.exhaust().getNormal());
                var axis = VehicleRenderFrame.direction(pose, localAxis);
                var nozzle = pose.toWorld(Vec3.atCenterOf(outlet).add(localAxis.scale(.51)));
                double distance = nozzle.distanceTo(camera);
                if (distance >= MAX_DISTANCE) continue;
                double length = .48 + Math.sqrt(power)*(jet.rocket() ? 8.0 :
                        (steam ? 4.7 : 6.2)*Math.sqrt(scale));
                length *= 1 + 2*flash;
                var end = nozzle.add(axis.scale(length));
                if (!event.getFrustum().isVisible(new AABB(nozzle, end).inflate(jet.rocket() ? 1.4 : scale*2.65))) continue;
                if(steam && vapor==null) vapor=VAPOR_BUFFERS.getBuffer(VAPOR);
                if(!steam && electric==null) electric=buffers.getBuffer(EXHAUST);
                var consumer=steam ? vapor : electric;
                double opacity = Math.max(flash,fade) * Math.clamp((MAX_DISTANCE - distance) / 20, 0, 1);
                int phase = (int) (jet.cell().asLong() ^ entry.getKey().asLong()) & 255;
                var localSide = jet.exhaust().getAxis().isVertical() ? EAST : UP;
                var side = VehicleRenderFrame.direction(pose, localSide).normalize();
                boolean contact=false;
                if(!jet.rocket() && axis.y<-.15 && distance<56) {
                    var c=motion.contact();
                    GroundWash.sample(activeLevel,c,nozzle,axis,length,power,scale,distance);
                    if(c.point!=null) {
                        double along=(c.point.y-nozzle.y)/axis.y;
                        if(along>0 && along<=length) {
                            var spot=nozzle.add(axis.scale(along));
                            if(spot.distanceToSqr(c.point)<.64) {
                                contact=true;
                                end=spot;
                                int color=(int)(opacity*c.intensity*255)<<24 | (phase<<8) | (steam?203:202);
                                splash(consumer, transform, spot.subtract(camera), scale,
                                        nozzle.y - spot.y, color);
                            }
                        }
                    }
                }
                draw(consumer, transform, camera, nozzle, end, axis, side, power, opacity, phase, jet.rocket(), steam, scale*(1+.32*flash),contact);
                if(!contact && distance<84)
                    motion.trail().emit(nozzle,axis,length,.42+scale*.72,power*opacity,time,phase);
                double strength=opacity*Math.sqrt(power)*Math.clamp((distance-1.0)/2,0,1);
                if(strength>.03){
                    if(electric==null)electric=buffers.getBuffer(EXHAUST);
                    var light=nozzle.subtract(camera).add(axis.scale(Math.min(scale*.64,end.distanceTo(nozzle)*.24)));
                    int hue=steam?0xcadfff:jet.rocket()?0xff6314:0x49baff;
                    int alpha=(int)(255*Math.clamp(strength*(steam?.34:1.06),0,1));
                    if (!contact && (flash>.05 || hull.boosting() && motion.target()>0 && now-hull.received() < STALE_MS)) {
                        int tint = jet.rocket() ? 0xff681b : steam ? 0x9addff : 0x308aff;
                        int glow = (int)(Math.min(1, strength*1.5)*225);
                        (flash>0 ? outletMotion : motion).trail().glow.sample(nozzle.add(axis.scale(.35*scale)), time,
                                scale*(jet.rocket() ? 1.25 : .88), (glow<<24)|tint, jet.rocket());
                    }
                    ExhaustTrail.sprite(electric,transform,light,right,up,scale*2.35*(1+flash),48,alpha<<24|hue);
                }
                if (++drawn >= MAX_VISIBLE_JETS) break;
            }
            if (drawn >= MAX_VISIBLE_JETS) break;
        }
        if (!PressureEffects.empty() && game.options.particles().get() != ParticleStatus.MINIMAL) {
            if (electric == null) electric = buffers.getBuffer(EXHAUST);
            PressureEffects.draw(electric,transform,camera,time,event.getRenderTick(),game.options.particles().get());
        }
        if (!BoostTrail.empty()) {
            if (electric == null) electric = buffers.getBuffer(EXHAUST);
            BoostTrail.draw(electric,transform,camera,time);
        }
        if (!BreakupTrail.empty()) {
            if (electric == null) electric = buffers.getBuffer(EXHAUST);
            if (vapor == null) vapor = VAPOR_BUFFERS.getBuffer(VAPOR);
            BreakupTrail.draw(electric, vapor, transform, camera, right, up, time, event.getRenderTick(), game.options.particles().get());
        }
        if(electric!=null) buffers.endBatch(EXHAUST);
        if(!GroundWash.empty() || !ExhaustTrail.empty()){
            if(vapor==null)vapor=VAPOR_BUFFERS.getBuffer(VAPOR);
            GroundWash.draw(vapor,transform,camera,right,up,time);
            ExhaustTrail.draw(vapor,transform,camera,right,up,time);
        }
        if(vapor!=null) VAPOR_BUFFERS.endBatch(VAPOR);
    }

    private static void draw(VertexConsumer out, Matrix4f matrix, Vec3 camera, Vec3 nozzle, Vec3 end,
                             Vec3 axis, Vec3 side, double power, double opacity, int phase, boolean rocket, boolean steam, double scale,boolean contact) {
        Vec3 eye = camera.subtract(nozzle).normalize();
        Vec3 perpendicular = axis.cross(side).normalize();
        double alignment = Math.abs(axis.dot(eye));
        Vec3 start = nozzle.subtract(camera);
        Vec3 tip = end.subtract(camera);
        double radius = rocket ? 1.05 + .19*power : scale*(1.25+.18*power)*(steam ? 1.20 : 1.40);
        int strength = (int) (255 * power);
        int alpha = (int) (255 * opacity);
        int mode = rocket ? 51 : steam ? 102 : 0;
        double first = Math.abs(perpendicular.dot(eye));
        double second = Math.abs(side.dot(eye));
        double total = Math.max(1e-6, first + second);
        int rgb = strength << 16 | phase << 8 | mode;
        if(rocket) {
            strip(out,matrix,start,tip,side.scale(radius),(int)(alpha*first/total)<<24|rgb);
            strip(out,matrix,start,tip,perpendicular.scale(radius),(int)(alpha*second/total)<<24|rgb);
        } else {
            Vec3 across = axis.cross(eye);
            across = across.lengthSqr() > 1.e-8 ? across.normalize() : side;
            int tint = strength << 16 | phase << 8 | (contact ? mode + 1 : mode);
            volume(out, matrix, start, tip, axis, across, radius, alpha << 24 | tint);
            return;
        }

        // Looking directly up the nozzle collapses the strip to a line. Fade in a short glow on its face.
        if (alignment < .82) return;
        double cap = Math.clamp((alignment - .82) / .18, 0, 1);
        double capSize = .52;
        Vec3 horizontal = side.scale(capSize);
        Vec3 vertical = axis.cross(side).scale(capSize);
        Vec3 center = start;
        int color = (int) (alpha * cap) << 24 | strength << 16 | phase << 8 | (153 + mode);
        vertex(out, matrix, center.subtract(horizontal).subtract(vertical), 0, 0, color);
        vertex(out, matrix, center.add(horizontal).subtract(vertical), 1, 0, color);
        vertex(out, matrix, center.add(horizontal).add(vertical), 1, 1, color);
        vertex(out, matrix, center.subtract(horizontal).add(vertical), 0, 1, color);
    }

    private static final int SIDES = 16;
    private static final double[] COS = new double[SIDES], SIN = new double[SIDES];
    static {
        for (int i = 0; i < SIDES; i++) {
            COS[i] = Math.cos(2 * Math.PI * i / SIDES);
            SIN[i] = Math.sin(2 * Math.PI * i / SIDES);
        }
    }

    // Local X is perpendicular to the eye/axis plane, Y points toward the eye,
    // and Z runs from nozzle to tip. In radius units the eye is (0, radial, axial).
    private static final int[][] FACES = {
            {0,1,3,2}, {4,6,7,5}, {2,3,7,6}, {0,4,5,1}, {0,2,6,4}, {1,5,7,3}
    };

    private static void volume(VertexConsumer out, Matrix4f matrix, Vec3 start, Vec3 tip,
                               Vec3 axis, Vec3 across, double radius, int color) {
        Vec3 towardEye = across.cross(axis);
        double length = tip.distanceTo(start);
        if (length < .001) return;
        float radial = (float)(-start.dot(towardEye) / radius);
        float axial = (float)(-start.dot(axis) / radius);
        int aspect = Math.clamp(Math.round(length / radius * 2048), 1, 32767);
        // Render only the entry faces of the bounding box. For an eye within the
        // near clip distance use the exit faces instead, still one sample per ray.
        double margin = .12 / radius;
        boolean inside = radial <= 1 + margin && axial >= -margin && axial <= length / radius + margin;
        Vec3 dx = across.scale(radius), dy = towardEye.scale(radius);
        for (int face = 0; face < FACES.length; face++) {
            boolean entry = switch (face) {
                case 0 -> axial < 0;
                case 1 -> axial > length / radius;
                case 2 -> radial > 1;
                default -> false;
            };
            if (entry == inside) continue;
            for (int corner : FACES[face]) {
                Vec3 base = (corner & 4) == 0 ? start : tip;
                Vec3 edge = (corner & 2) == 0 ? base.subtract(dy) : base.add(dy);
                Vec3 point = (corner & 1) == 0 ? edge.subtract(dx) : edge.add(dx);
                out.addVertex(matrix, (float)point.x, (float)point.y, (float)point.z)
                        .setUv(radial, axial).setColor(color).setUv2(corner + 1 + (inside ? 8 : 0), aspect);
            }
        }
    }

    // Revolve a rounded central cap into a shallow skirt on the hit face.
    private static final double[] RADII = {0, .28, .52, .78, 1.15, 1.75, 2.65};
    private static final double[] HEIGHTS = {.79, .73, .52, .30, .16, .075, 0};

    private static void splash(VertexConsumer out, Matrix4f matrix, Vec3 center, double scale,
                               double clearance, int color) {
        double height = Math.min(scale, clearance);
        for (int i = 0; i < SIDES; i++) {
            int next = (i + 1) % SIDES;
            Vec3 a = center.add(0, height * HEIGHTS[0], 0), b = a;
            for (int k = 1; k < RADII.length; k++) {
                double r = scale * RADII[k], y = height * HEIGHTS[k];
                Vec3 c = center.add(r * COS[i], y, r * SIN[i]);
                Vec3 d = center.add(r * COS[next], y, r * SIN[next]);
                float u = (float)i / SIDES, v = (float)(i + 1) / SIDES;
                vertex(out, matrix, a, u, (float)RADII[k-1], color);
                vertex(out, matrix, b, v, (float)RADII[k-1], color);
                vertex(out, matrix, d, v, (float)RADII[k], color);
                vertex(out, matrix, c, u, (float)RADII[k], color);
                a = c;
                b = d;
            }
        }
    }

    private static void strip(VertexConsumer out, Matrix4f matrix, Vec3 start, Vec3 tip, Vec3 width, int color) {
        vertex(out, matrix, start.subtract(width), 0, 0, color);
        vertex(out, matrix, start.add(width), 1, 0, color);
        vertex(out, matrix, tip.add(width), 1, 1, color);
        vertex(out, matrix, tip.subtract(width), 0, 1, color);
    }

    static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, float u, float v, int color) {
        out.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setUv(u, v).setColor(color).setUv2(0, 0);
    }
}
