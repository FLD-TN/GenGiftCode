package com.dex.gengiftcode;

import com.dex.gengiftcode.code.CodeNames;
import com.dex.gengiftcode.code.GiftCode;
import com.dex.gengiftcode.code.RedeemRules;
import com.dex.gengiftcode.code.RedeemRules.Context;
import com.dex.gengiftcode.code.RedeemRules.Gate;
import com.dex.gengiftcode.code.RedeemRules.Result;
import com.dex.gengiftcode.data.Ledger;
import com.dex.gengiftcode.milestone.Milestone;
import com.dex.gengiftcode.milestone.MilestonePlan;
import com.dex.gengiftcode.util.Numbers;
import com.dex.gengiftcode.util.Text;
import com.dex.gengiftcode.util.Times;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicTest {

    @BeforeAll
    static void zone() {
        Times.zone(ZoneId.of("UTC"));
    }

    // ------------------------------------------------------------ times

    @Test
    void lengthsAndDates() {
        assertEquals(7L * 86_400_000L, Times.parseLength("7d"));
        assertEquals(12L * 3_600_000L + 30L * 60_000L, Times.parseLength("12h30m"));
        assertEquals(0, Times.parseLength("12x"));
        assertEquals(0, Times.parseLength("2026-12-31"));
        long d = Times.parseDate("2026-12-31 23:59");
        assertEquals(d, Times.parseDate("31/12/2026 23:59"));
        assertEquals(d, Times.parseDate("2026-12-31T23:59:00"));
        assertEquals("2026-12-31 23:59", Times.store(d));
        assertEquals(0, Times.parseDate("none"));
        assertEquals(-1, Times.parseDate("mai"));
        assertEquals(1000 + 3_600_000L, Times.parseInput("1h", 1000));
        assertEquals(-1, Times.parseInput("abc", 1000));
    }

    @Test
    void timeLeftShowsTwoUnits() {
        assertEquals("2 ngày 3 giờ", Times.left(2 * 86_400_000L + 3 * 3_600_000L + 5 * 60_000L));
        assertEquals("45 phút", Times.minutes(45));
        assertEquals("1 giờ 30 phút", Times.minutes(90));
        assertEquals("1 giây", Times.left(10));
    }

    @Test
    void numbersAndColours() {
        assertEquals("1.250", Numbers.format(1250));
        assertEquals("1.000.000", Numbers.format(1_000_000));
        assertEquals("§x§f§f§d§1§6§6A§aB", Text.color("&#FFD166A&aB"));
        assertEquals("AB", Text.strip("&#FFD166A&aB"));
        var c = Text.component("&#FFD166Mốc");
        assertEquals("Mốc", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c));
        String hex = String.valueOf(c.color() != null ? c.color().asHexString()
                : c.children().get(0).color().asHexString());
        assertEquals("#ffd166", hex);
    }

    // ------------------------------------------------------------ names

    @Test
    void namesAreExactAndUnique() {
        List<String> have = List.of("OAX902sS");
        assertEquals(CodeNames.Problem.OK, CodeNames.check("NewCode_1", have));
        assertEquals(CodeNames.Problem.TAKEN, CodeNames.check("oax902ss", have));
        assertEquals(CodeNames.Problem.RESERVED, CodeNames.check("LIST", have));
        assertEquals(CodeNames.Problem.INVALID, CodeNames.check("có dấu", have));
        assertEquals(CodeNames.Problem.INVALID, CodeNames.check("a".repeat(33), have));
        String r = CodeNames.random("TET");
        assertEquals(11, r.length());
        assertTrue(r.startsWith("TET"));
    }

    // ------------------------------------------------------------ redeem rules

    private static Context ctx(long now, long expiry, Gate gate, boolean perm, long play, int used, int byPlayer, int byIp) {
        return new Context(now, expiry, gate, perm, play, used, byPlayer, byIp);
    }

    @Test
    void checksInOrder() {
        GiftCode c = new GiftCode("A");
        c.maxUses = 10;
        c.playerMaxUses = 1;
        c.ipMaxUses = 1;
        c.requiredPlaytime = 60;
        c.permission = "vip";
        c.start = 100;
        Context ok = ctx(200, 0, Gate.NONE, true, 60, 0, 0, 0);
        assertEquals(Result.OK, RedeemRules.check(c, ok));

        c.enabled = false;
        assertEquals(Result.DISABLED, RedeemRules.check(c, ok));
        c.enabled = true;
        assertEquals(Result.NOT_STARTED, RedeemRules.check(c, ctx(50, 0, Gate.NONE, true, 60, 0, 0, 0)));
        assertEquals(Result.EXPIRED, RedeemRules.check(c, ctx(200, 150, Gate.NONE, true, 60, 0, 0, 0)));
        assertEquals(Result.MILESTONE_LOCKED, RedeemRules.check(c, ctx(200, 0, Gate.LOCKED, true, 60, 0, 0, 0)));
        assertEquals(Result.OK, RedeemRules.check(c, ctx(200, 0, Gate.OPEN, true, 60, 0, 0, 0)));
        assertEquals(Result.NO_PERMISSION, RedeemRules.check(c, ctx(200, 0, Gate.NONE, false, 60, 0, 0, 0)));
        assertEquals(Result.PLAYTIME, RedeemRules.check(c, ctx(200, 0, Gate.NONE, true, 59, 0, 0, 0)));
        assertEquals(Result.EXHAUSTED, RedeemRules.check(c, ctx(200, 0, Gate.NONE, true, 60, 10, 0, 0)));
        assertEquals(Result.PLAYER_LIMIT, RedeemRules.check(c, ctx(200, 0, Gate.NONE, true, 60, 3, 1, 0)));
        assertEquals(Result.IP_LIMIT, RedeemRules.check(c, ctx(200, 0, Gate.NONE, true, 60, 3, 0, 1)));
    }

    @Test
    void unlimitedAndOff() {
        GiftCode c = new GiftCode("B");
        c.maxUses = -1;
        c.playerMaxUses = -1;
        c.ipMaxUses = 0;
        assertEquals(Result.OK, RedeemRules.check(c, ctx(1, 0, Gate.NONE, false, 0, 99999, 500, 500)));
        assertEquals(RedeemRules.Status.ACTIVE, RedeemRules.status(c, 1, 0, 99999));
        c.maxUses = 5;
        assertEquals(RedeemRules.Status.EXHAUSTED, RedeemRules.status(c, 1, 0, 5));
    }

    // ------------------------------------------------------------ milestones

    private static Milestone m(String id, int players, String code) {
        return new Milestone(id, players, code, "YELLOW", "GREEN", 0);
    }

    @Test
    void milestonesRunOneAtATime() {
        List<Milestone> list = List.of(m("moc50", 50, "A"), m("moc70", 70, "B"), m("moc90", 90, "C"));
        // 70 players online does not matter: moc50 runs until its code is used up
        MilestonePlan.Result r = MilestonePlan.plan(list, Set.of(), x -> false, x -> false);
        assertEquals(0, r.current());
        assertTrue(r.newlyDone().isEmpty());
        // code A used up: moc50 becomes done, moc70 runs
        r = MilestonePlan.plan(list, Set.of(), x -> false, x -> x.code().equals("A"));
        assertEquals(1, r.current());
        assertEquals(List.of("moc50"), r.newlyDone());
        // code B missing: passed over without being done
        r = MilestonePlan.plan(list, Set.of("moc50"), x -> x.code().equals("B"), x -> false);
        assertEquals(2, r.current());
        assertTrue(r.newlyDone().isEmpty());
        // all done
        r = MilestonePlan.plan(list, Set.of("moc50", "moc70", "moc90"), x -> false, x -> false);
        assertEquals(-1, r.current());
    }

    // ------------------------------------------------------------ ledger

    @Test
    void ledgerCountsPerPlayerAndIp() {
        Ledger l = new Ledger();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        l.add("A", a, "1.1.1.1");
        l.add("A", b, "1.1.1.1");
        l.add("B", a, "2.2.2.2");
        assertEquals(2, l.total("A"));
        assertEquals(1, l.of("A", a));
        assertEquals(2, l.ofIp("A", "1.1.1.1"));
        assertEquals(2, l.codesOf(a));
        l.rename("A", "A2");
        assertEquals(0, l.total("A"));
        assertEquals(2, l.total("A2"));
        l.clear("A2");
        assertEquals(0, l.total("A2"));
        assertEquals(1, l.codesOf(a));
    }
}
