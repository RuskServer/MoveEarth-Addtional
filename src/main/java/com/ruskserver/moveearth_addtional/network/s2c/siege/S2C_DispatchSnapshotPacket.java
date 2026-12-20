package com.ruskserver.moveearth_addtional.network.s2c.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record S2C_DispatchSnapshotPacket(boolean openScreen, long openTick, UUID ownNationId, boolean member,
        boolean admin, boolean canManageSiege, boolean canManageTreasury, boolean canManageDispatch,
        boolean canManageDiplomacy, Settings settings,
        List<ContractView> contracts, List<NationOption> nations, List<CoreOption> cores,
        List<HistoryView> history) implements CustomPacketPayload {
    private static final int MAX_ROWS = 256;
    public static final Type<S2C_DispatchSnapshotPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "dispatch_snapshot"));
    public static final StreamCodec<FriendlyByteBuf, S2C_DispatchSnapshotPacket> STREAM_CODEC =
            StreamCodec.of(S2C_DispatchSnapshotPacket::write, S2C_DispatchSnapshotPacket::read);

    public S2C_DispatchSnapshotPacket {
        if (settings == null) settings = Settings.DISABLED;
        contracts = contracts == null ? List.of() : List.copyOf(contracts);
        nations = nations == null ? List.of() : List.copyOf(nations);
        cores = cores == null ? List.of() : List.copyOf(cores);
        history = history == null ? List.of() : List.copyOf(history);
    }

    private static void write(FriendlyByteBuf buffer, S2C_DispatchSnapshotPacket value) {
        buffer.writeBoolean(value.openScreen); buffer.writeVarLong(value.openTick); writeUuid(buffer, value.ownNationId);
        buffer.writeBoolean(value.member); buffer.writeBoolean(value.admin);
        buffer.writeBoolean(value.canManageSiege); buffer.writeBoolean(value.canManageTreasury);
        buffer.writeBoolean(value.canManageDispatch); buffer.writeBoolean(value.canManageDiplomacy);
        value.settings.write(buffer);
        writeList(buffer, value.contracts, (target, row) -> row.write(target));
        writeList(buffer, value.nations, (target, row) -> row.write(target));
        writeList(buffer, value.cores, (target, row) -> row.write(target));
        writeList(buffer, value.history, (target, row) -> row.write(target));
    }

    private static S2C_DispatchSnapshotPacket read(FriendlyByteBuf buffer) {
        boolean open = buffer.readBoolean(); long tick = buffer.readVarLong(); UUID ownNation = readUuid(buffer);
        boolean member = buffer.readBoolean(); boolean admin = buffer.readBoolean();
        boolean siege = buffer.readBoolean(); boolean treasury = buffer.readBoolean();
        boolean dispatch = buffer.readBoolean(); boolean diplomacy = buffer.readBoolean();
        Settings settings = Settings.read(buffer);
        return new S2C_DispatchSnapshotPacket(open, tick, ownNation, member, admin, siege, treasury,
                dispatch, diplomacy, settings, readList(buffer, ContractView::read),
                readList(buffer, NationOption::read), readList(buffer, CoreOption::read),
                readList(buffer, HistoryView::read));
    }

    private static <T> void writeList(FriendlyByteBuf buffer, List<T> values, Writer<T> writer) {
        int size = Math.min(MAX_ROWS, values.size()); buffer.writeVarInt(size);
        for (int i = 0; i < size; i++) writer.write(buffer, values.get(i));
    }
    private static <T> List<T> readList(FriendlyByteBuf buffer, Reader<T> reader) {
        int size = buffer.readVarInt();
        if (size < 0 || size > MAX_ROWS) throw new IllegalArgumentException("Dispatch snapshot list is too large");
        List<T> result = new ArrayList<>(size); for (int i = 0; i < size; i++) result.add(reader.read(buffer));
        return List.copyOf(result);
    }
    private static void writeUuid(FriendlyByteBuf buffer, UUID id) { buffer.writeBoolean(id != null); if (id != null) buffer.writeUUID(id); }
    private static UUID readUuid(FriendlyByteBuf buffer) { return buffer.readBoolean() ? buffer.readUUID() : null; }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> com.ruskserver.moveearth_addtional.client.ClientPacketHandler.handleDispatch(this));
    }

    public record Settings(boolean dispatchEnabled, boolean dispatchMoneyEnabled, int dispatchMaxMinutes) {
        public static final Settings DISABLED = new Settings(false,false,0);
        void write(FriendlyByteBuf b) {
            b.writeBoolean(dispatchEnabled); b.writeBoolean(dispatchMoneyEnabled); b.writeVarInt(dispatchMaxMinutes);
        }
        static Settings read(FriendlyByteBuf b) { return new Settings(b.readBoolean(), b.readBoolean(), b.readVarInt()); }
    }
    public record ContractView(UUID id, long revision, String state, String employer, String provider,
                               String side, String target, List<String> participants, int consentCount,
                               long pricePerMinute, long maximumTicks, long billedTicks,
                               long ownEscrow, boolean employerApproved,
                               boolean providerApproved, boolean viewerParticipant,
                               boolean viewerConsented, String endReason, boolean viewerEmployer,
                               boolean viewerProvider, long flatFee) {
        void write(FriendlyByteBuf b) { b.writeUUID(id); b.writeVarLong(revision); b.writeUtf(state, 32);
            b.writeUtf(employer, 64); b.writeUtf(provider, 64); b.writeUtf(side, 16); b.writeUtf(target, 96);
            writeList(b, participants, (buf, text) -> buf.writeUtf(text, 64)); b.writeVarInt(consentCount);
            b.writeVarLong(pricePerMinute); b.writeVarLong(maximumTicks); b.writeVarLong(billedTicks);
            b.writeVarLong(ownEscrow); b.writeBoolean(employerApproved);
            b.writeBoolean(providerApproved); b.writeBoolean(viewerParticipant);
            b.writeBoolean(viewerConsented); b.writeUtf(endReason == null ? "" : endReason, 64);
            b.writeBoolean(viewerEmployer); b.writeBoolean(viewerProvider); b.writeVarLong(Math.max(0L, flatFee)); }
        static ContractView read(FriendlyByteBuf b) { return new ContractView(b.readUUID(), b.readVarLong(),
                b.readUtf(32), b.readUtf(64), b.readUtf(64), b.readUtf(16), b.readUtf(96),
                readList(b, value -> value.readUtf(64)), b.readVarInt(), b.readVarLong(), b.readVarLong(),
                b.readVarLong(), b.readVarLong(), b.readBoolean(), b.readBoolean(),
                b.readBoolean(), b.readBoolean(), b.readUtf(64), b.readBoolean(), b.readBoolean(),
                b.readVarLong()); }
    }
    public record NationOption(UUID id, String name, String tag, List<MemberOption> members) {
        void write(FriendlyByteBuf b) { b.writeUUID(id); b.writeUtf(name, 64); b.writeUtf(tag, 16);
            writeList(b, members, (target, row) -> row.write(target)); }
        static NationOption read(FriendlyByteBuf b) { return new NationOption(b.readUUID(), b.readUtf(64),
                b.readUtf(16), readList(b, MemberOption::read)); }
    }
    public record MemberOption(UUID id, String name) {
        void write(FriendlyByteBuf b) { b.writeUUID(id); b.writeUtf(name, 32); }
        static MemberOption read(FriendlyByteBuf b) { return new MemberOption(b.readUUID(), b.readUtf(32)); }
    }
    /** A dispatch target. Deliberately no dimension or position: every player receives the full list. */
    public record CoreOption(UUID id, UUID nationId, String owner, String type) {
        void write(FriendlyByteBuf b) { b.writeUUID(id); b.writeUUID(nationId); b.writeUtf(owner, 64);
            b.writeUtf(type, 16); }
        static CoreOption read(FriendlyByteBuf b) { return new CoreOption(b.readUUID(), b.readUUID(), b.readUtf(64),
                b.readUtf(16)); }
        /** Short id shown to tell a nation's cores apart, matching how contracts name their target. */
        public String shortId() { return id.toString().substring(0, 8); }
    }
    public record HistoryView(long openTick, String type, String primary, String secondary, List<String> details) {
        void write(FriendlyByteBuf b) { b.writeVarLong(openTick); b.writeUtf(type, 32); b.writeUtf(primary, 64);
            b.writeUtf(secondary, 64); writeList(b, details, (buf, text) -> buf.writeUtf(text, 128)); }
        static HistoryView read(FriendlyByteBuf b) { return new HistoryView(b.readVarLong(), b.readUtf(32),
                b.readUtf(64), b.readUtf(64), readList(b, value -> value.readUtf(128))); }
    }
    private interface Writer<T> { void write(FriendlyByteBuf buffer, T value); }
    private interface Reader<T> { T read(FriendlyByteBuf buffer); }
}
