package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DesignPresetsTest {
    @TempDir Path dir;

    @Test void librariesRemainSeparateAfterReopening() throws IOException {
        var first = new DesignPresets<>(dir.resolve("cannon.json"), CannonDesign.class);
        var second = new DesignPresets<>(dir.resolve("ammunition.json"), AmmunitionDesign.class);
        String key="試作 / A";
        var round = new AmmunitionDesign(73,340,AmmunitionDesign.Kind.BURST,AmmunitionDesign.Tracer.CYAN);
        first.write(key,null,CannonDesign.DEFAULT);
        second.write(key,null,round);
        assertEquals(CannonDesign.DEFAULT,new DesignPresets<>(dir.resolve("cannon.json"),CannonDesign.class).read().get(key));
        assertEquals(round,second.read().get(key));
        assertThrows(IOException.class,()->second.write(key,null,AmmunitionDesign.DEFAULT));
        second.write(key,round,AmmunitionDesign.DEFAULT);
        assertEquals(AmmunitionDesign.DEFAULT,second.read().get(key));
        first.write(key,CannonDesign.DEFAULT,null);
        assertTrue(first.read().isEmpty());
        assertEquals(1,second.read().size());
    }

    @Test void refuseInvalidNamesAndNeverOverwriteUnreadableFiles() throws IOException {
        Path file=dir.resolve("bad.json");
        var presets = new DesignPresets<>(file,CannonDesign.class);
        for (String key : new String[]{"  ","a".repeat(33),"a\nb"})
            assertThrows(IOException.class,()->presets.write(key,null,CannonDesign.DEFAULT));
        for (String json : new String[]{"{","{\"version\":2}","{\"version\":1,\"entries\":{\"bad\":{}}}"}) {
            Files.writeString(file,json);
            assertThrows(IOException.class,()->presets.write("A",null,CannonDesign.DEFAULT));
            assertEquals(json,Files.readString(file));
        }
    }
}
