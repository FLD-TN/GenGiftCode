package com.dex.gengiftcode;

import com.dex.gengiftcode.code.CodeStore;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.util.Times;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class CodeStoreTest {

    @Test
    void savesAndReadsBack(@TempDir Path dir) {
        Times.zone(ZoneId.of("UTC"));
        File f = dir.resolve("codes.yml").toFile();
        CodeStore s = new CodeStore(f, Logger.getLogger("test"));
        s.load();
        GiftCode a = new GiftCode("OAX902sS");
        a.maxUses = 5;
        a.playerMaxUses = -1;
        a.ipMaxUses = 2;
        a.requiredPlaytime = 60;
        a.permission = "vip.code";
        a.expiry = Times.parseDate("2026-12-31 23:59");
        a.listed = false;
        a.commands = new java.util.ArrayList<>(List.of("eco give %player% 100"));
        a.messages = new java.util.ArrayList<>(List.of("&aChúc mừng"));
        s.add(a);
        s.add(new GiftCode("Second"));
        s.save();

        CodeStore r = new CodeStore(f, Logger.getLogger("test"));
        r.load();
        assertEquals(List.of("OAX902sS", "Second"), List.copyOf(r.names()));
        GiftCode b = r.get("OAX902sS");
        assertEquals(5, b.maxUses);
        assertEquals(-1, b.playerMaxUses);
        assertEquals(2, b.ipMaxUses);
        assertEquals(60, b.requiredPlaytime);
        assertEquals("vip.code", b.permission);
        assertEquals(a.expiry, b.expiry);
        assertEquals(0, b.start);
        assertFalse(b.listed);
        assertEquals(List.of("eco give %player% 100"), b.commands);
        assertEquals(List.of("&aChúc mừng"), b.messages);
        // players need the exact name, admin lookups do not
        assertNull(r.get("oax902ss"));
        assertSame(b, r.find("oax902ss"));

        r.rename(b, "Renamed");
        assertEquals(List.of("Renamed", "Second"), List.copyOf(r.names()));
    }

    @Test
    void brokenFileIsNeverOverwritten(@TempDir Path dir) throws Exception {
        File f = dir.resolve("codes.yml").toFile();
        Files.writeString(f.toPath(), "A:\n  enabled: [oops\n");
        CodeStore s = new CodeStore(f, Logger.getLogger("test"));
        s.load();
        s.add(new GiftCode("B"));
        s.save();
        assertEquals("A:\n  enabled: [oops\n", Files.readString(f.toPath()));
    }
}
