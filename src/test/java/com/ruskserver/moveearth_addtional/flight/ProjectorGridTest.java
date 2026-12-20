package com.ruskserver.moveearth_addtional.flight;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProjectorGridTest {
    @Test void anyMissingCellPreventsAssemblyOnAllSixFaces() {
        var origin = new BlockPos(-16, 100, 15);
        for (var face : Direction.values()) {
            var cells = new HashSet<BlockPos>();
            for (var cell : ProjectorGrid.plane(origin,face)) {
                assertEquals(0, face.getAxis().choose(cell.getX()-origin.getX(),cell.getY()-origin.getY(),cell.getZ()-origin.getZ()));
                cells.add(cell.immutable());
            }
            assertEquals(9,cells.size());
            assertTrue(cells.remove(origin));
            assertEquals(ProjectorGrid.MATCH,ProjectorGrid.inspect(origin,face,
                    p -> cells.contains(p) ? ProjectorGrid.MATCH : ProjectorGrid.MISMATCH));
            for (var gap : cells) {
                assertEquals(ProjectorGrid.MISMATCH,ProjectorGrid.inspect(origin,face,
                        p -> gap.equals(p) ? ProjectorGrid.MISMATCH : ProjectorGrid.MATCH));
                assertEquals(ProjectorGrid.UNKNOWN,ProjectorGrid.inspect(origin,face,
                        p -> gap.equals(p) ? ProjectorGrid.UNKNOWN : ProjectorGrid.MATCH));
            }
        }
    }

    private JsonObject read(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/moveearth_addtional/"+path+".json")) {
            assertNotNull(stream,path);
            return JsonParser.parseString(new String(stream.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test void eachFaceAndIndicatorHasOneModelAndEdgesHaveNoGeometry() throws IOException {
        for (var id : List.of("ship_connector","tractor_beam")) {
            var parts = read("blockstates/"+id).getAsJsonArray("multipart");
            for (var face : Direction.values()) for (int mode=0;mode<=2;mode++)
                for (int status=0;status<(id.equals("ship_connector")?4:1);status++) {
                    int count=0;
                    for (var el : parts) {
                        var part=el.getAsJsonObject();
                        var when=part.getAsJsonObject("when");
                        if (when.get("array").getAsInt()!=mode ||
                                when.has("status") && when.get("status").getAsInt()!=status ||
                                when.has("facing") && !when.get("facing").getAsString().equals(face.getSerializedName())) continue;
                        count++;
                        var model=read("models/"+part.getAsJsonObject("apply").get("model").getAsString().split(":")[1]);
                        assertEquals(mode!=2,model.has("model"));
                        assertEquals(mode==1,model.has("transform"));
                        if (mode==1) assertEquals("[3,3,1]",model.getAsJsonObject("transform").get("scale").toString());
                    }
                    assertEquals(1,count);
                }
        }
    }
}
