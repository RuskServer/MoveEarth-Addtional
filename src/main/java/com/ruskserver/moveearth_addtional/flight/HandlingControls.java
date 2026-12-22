package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class HandlingControls {
    private static final WeakHashMap<ServerPlayer,Long> last = new WeakHashMap<>();
    public record Command(int seat, boolean dock) implements CustomPacketPayload {
        public static final Type<Command> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"flight_handling"));
        static final StreamCodec<FriendlyByteBuf,Command> CODEC=StreamCodec.of(
                (b,c)->b.writeVarInt(c.seat).writeBoolean(c.dock),b->new Command(b.readVarInt(),b.readBoolean()));
        @Override public Type<Command> type(){return TYPE;}
    }

    public record Beam(BlockPos emitter,BlockPos marker,Direction face) implements CustomPacketPayload {
        static final Type<Beam> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"cargo_beam"));
        static final StreamCodec<FriendlyByteBuf,Beam> CODEC=StreamCodec.of(
                (b,v)->b.writeBlockPos(v.emitter).writeBlockPos(v.marker).writeByte(v.face.get3DDataValue()),
                b->new Beam(b.readBlockPos(),b.readBlockPos(),Direction.from3DDataValue(b.readUnsignedByte())));
        @Override public Type<Beam> type(){return TYPE;}
    }

    /** Dock codes match the block lamps. -1 means the device is absent. */
    public record Status(int seat, int emitters, int carried, int dock, int lights) implements CustomPacketPayload {
        public static final Type<Status> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "flight_devices"));
        static final StreamCodec<FriendlyByteBuf,Status> CODEC = StreamCodec.of(
                (b,v) -> b.writeVarInt(v.seat).writeVarInt(v.emitters).writeVarInt(v.carried).writeByte(v.dock).writeByte(v.lights),
                b -> new Status(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByte(), b.readByte()));
        @Override public Type<Status> type() { return TYPE; }
    }

    public record Lamps(int seat) implements CustomPacketPayload {
        public static final Type<Lamps> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID,"flight_lamps"));
        static final StreamCodec<FriendlyByteBuf,Lamps> CODEC = StreamCodec.of(
                (b,v) -> b.writeVarInt(v.seat), b -> new Lamps(b.readVarInt()));
        @Override public Type<Lamps> type() { return TYPE; }
    }

    private static void toggleLights(ServerPlayer p, int id) {
        var level = p.serverLevel();
        if (!(p.getVehicle() instanceof FlightSeat seat) || seat.getId()!=id || !FlightControl.valid(seat,level)) return;
        long now=level.getGameTime();
        if (now<last.getOrDefault(p,-1L)) return;
        last.put(p,now+10);
        var ship=LunarShips.find(level,seat.ship).orElse(null);
        if (ship==null) return;
        var origin=LunarShips.backingBlock(level,seat.ship,BlockPos.ZERO).orElse(null);
        if (origin==null) return;
        var lamps=new java.util.ArrayList<BlockPos>();
        boolean enable=true;
        for (var e:ship.blocks().entrySet()) if (e.getValue().getBlock() instanceof AviationLightBlock) {
            var pos=origin.offset(e.getKey());
            var state=level.getBlockState(pos);
            if (!(state.getBlock() instanceof AviationLightBlock)) continue;
            lamps.add(pos);
            if (state.getValue(AviationLightBlock.ON)) enable=false;
        }
        for (var pos:lamps) {
            var state=level.getBlockState(pos);
            if (state.getBlock() instanceof AviationLightBlock && state.getValue(AviationLightBlock.ON)!=enable)
                level.setBlock(pos,state.setValue(AviationLightBlock.ON,enable),2);
        }
    }

    public record Setting(int seat, boolean mode) implements CustomPacketPayload {
        public static final Type<Setting> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "flight_quick_setting"));
        static final StreamCodec<FriendlyByteBuf,Setting> CODEC = StreamCodec.of(
                (b,v) -> b.writeVarInt(v.seat).writeBoolean(v.mode),
                b -> new Setting(b.readVarInt(), b.readBoolean()));
        @Override public Type<Setting> type() { return TYPE; }
    }

    // A request carries no trusted state. Only the server computes the two flags.
    public record Availability(int seat, boolean capture, boolean dock) implements CustomPacketPayload {
        public static final Type<Availability> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "flight_availability"));
        static final StreamCodec<FriendlyByteBuf,Availability> CODEC = StreamCodec.of(
                (b,v) -> b.writeVarInt(v.seat).writeBoolean(v.capture).writeBoolean(v.dock),
                b -> new Availability(b.readVarInt(), b.readBoolean(), b.readBoolean()));
        @Override public Type<Availability> type() { return TYPE; }
    }

    private static final WeakHashMap<ServerPlayer,Long> nextScan = new WeakHashMap<>();

    private static void scan(ServerPlayer player, int id) {
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (!(player.getVehicle() instanceof FlightSeat seat) || seat.getId() != id
                || now < nextScan.getOrDefault(player,-1L) || !FlightControl.valid(seat,level)) return;
        nextScan.put(player,now+5);
        var nation = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        var hull = LunarShips.find(level,seat.ship).orElse(null);
        boolean capture = false, dock = false;
        if (hull != null && nation != null && VehicleSavedData.get(player.server)
                .onBody(level.dimension().location(),seat.ship).filter(v -> nation.equals(v.nationId())).isPresent()) {
            var status = FlightControl.lastDevices(level,seat.ship);
            capture = status != null && status.emitters() > 0 && TractorBeams.carried(level,seat.ship)==0
                    && TractorBeams.canCapture(level,hull,nation);
            dock = status != null && status.dock() >= 0;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,new Availability(id,capture,dock));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.versioned("wheel-targets-v1").optional().playBidirectional(Availability.TYPE,Availability.CODEC,
                (msg,ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) scan(player,msg.seat());
                    else com.ruskserver.moveearth_addtional.client.flight.FlightWheel.targets(msg);
                }));
        var wheel = registrar.versioned("flight-wheel-v1").optional();
        registrar.versioned("flight-lights-v1").optional().playToServer(Lamps.TYPE,Lamps.CODEC,(msg,ctx) ->
                ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer p) toggleLights(p,msg.seat); }));
        registrar.versioned("flight-devices-v2").optional().playToClient(Status.TYPE, Status.CODEC, (msg,ctx) -> ctx.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.flight.FlightWheel.update(msg)));
        wheel.playToServer(Setting.TYPE, Setting.CODEC, (msg,ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || !(player.getVehicle() instanceof FlightSeat seat)
                    || seat.getId() != msg.seat || !FlightControl.valid(seat, player.serverLevel())
                    || !(player.serverLevel().getBlockEntity(seat.cockpit()) instanceof FlightFuel tank)) return;
            long now = player.serverLevel().getGameTime();
            if (now < last.getOrDefault(player, -1L)) return;
            last.put(player, now + 5);
            tank.configure(tank.settings().toggle(msg.mode));
            if (msg.mode) {
                seat.targetAltitude = Double.NaN;
                seat.allocator.reset();
                seat.controls = 0;
            }
        }));
        var network=registrar.versioned("flight-handling-v1").optional();
        network.playToServer(Command.TYPE,Command.CODEC,(msg,ctx)->ctx.enqueueWork(()->{
            if (ctx.player() instanceof ServerPlayer player && player.getVehicle() instanceof FlightSeat seat
                    && seat.getId()==msg.seat && FlightControl.valid(seat,player.serverLevel()))
                act(player,seat.ship,null,msg.dock);
        }));
        network.playToClient(Beam.TYPE,Beam.CODEC,(msg,ctx)->ctx.enqueueWork(()->
                com.ruskserver.moveearth_addtional.client.flight.TractorRenderer.update(msg)));
    }

    static boolean jointed(ServerLevel level,UUID id) {
        return LunarShips.listHinges(level).stream().anyMatch(h->id.equals(h.firstShip()) || id.equals(h.secondShip()));
    }

    static void use(ServerPlayer player,BlockPos clicked,BlockPos pos,boolean dock) {
        var level=player.serverLevel();
        if (player instanceof FakePlayer || !player.isAlive() || player.isSpectator()
                || VehicleSpace.distanceSquared(level,player,clicked)>64) return;
        UUID id=LunarShips.shipAtBacking(level,pos).orElse(null);
        if (id==null) {
            UUID locked=dock?Moorings.at(level,pos):null;
            if (locked==null) notify(player,dock?"ground":"missing");
            else act(player,locked,null,true);
            return;
        }
        LunarShips.rigidState(level,id).ifPresent(body->act(player,id,pos.subtract(body.backingOrigin()),dock));
    }

    private static void act(ServerPlayer player,UUID id,BlockPos local,boolean dock) {
        var level=player.serverLevel();
        long now=level.getGameTime();
        if (now<last.getOrDefault(player,-1L)) return;
        last.put(player,now+5);
        var nation=NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        if (nation==null || VehicleSavedData.get(player.server).onBody(level.dimension().location(),id)
                .filter(v->nation.equals(v.nationId())).isEmpty()) {
            notify(player,"access");
            return;
        }
        var hull=LunarShips.find(level,id).orElse(null);
        if (hull==null) { notify(player,"missing"); return; }
        notify(player,dock?Moorings.toggle(level,hull,local,nation):TractorBeams.toggle(level,hull,nation,local));
    }

    static void notify(ServerPlayer player,String key) {
        Component message=Component.translatable("flight.moveearth_addtional.handling."+key);
        player.displayClientMessage(switch (key) {
            case "magnet_on","magnet_off","captured","locked","released","unloaded","ground" -> MoveEarthMessage.info(message);
            default -> MoveEarthMessage.error(message);
        },true);
    }

    /**
     * Progressive feedback while auto-dock is armed. These are hints about the approach rather than
     * refused commands, so they use the informative style and only a successful lock is a success.
     */
    static void hint(ServerPlayer player, String key) {
        Component message = Component.translatable("flight.moveearth_addtional.handling." + key);
        player.displayClientMessage("locked".equals(key)
                ? MoveEarthMessage.success(message) : MoveEarthMessage.info(message), true);
    }
}
