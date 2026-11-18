package com.dex.gengiftcode.gencore;

import com.dex.gencore.api.GenMenuApi;
import com.dex.gengiftcode.code.RedeemService;

/**
 * Called by reflection when GenCore is enabled: the "played X minutes" rule reads the play time of GenPlayTime
 * (season, AFK not counted) through GenCore. Without GenPlayTime it stays on the vanilla statistic.
 */
public final class PlaytimeBridge {

    private PlaytimeBridge() {
    }

    public static void install() {
        RedeemService.playSeconds = p -> {
            GenMenuApi.PlaytimeProvider pr = GenMenuApi.playtimeProvider();
            return pr == null ? -1 : pr.playSeconds(p.getUniqueId());
        };
    }
}
