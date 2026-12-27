package dev.local.games.gskyfighter

import org.junit.Test

class CampaignTest {
    @Test fun legacyAndRestart() {
        val pilot = Pilot(71,2,1,44,3,5)
        val run = Campaign(pilot,null)
        check(run.page == Page.READY && run.flight!!.level == 3)
        run.navigate(Page.RESTART)
        run.navigate(run.cancelRestart())
        check(run.page == Page.READY && run.flight!!.level == 3)
        run.launch(true,640f,1f)
        val next = Campaign(pilot.copy(),run.checkpoint())
        check(next.flight!!.level == 1 && next.flight!!.score == 0)
        check(pilot == Pilot(71,2,1,44,3,5))
        check(Campaign(pilot,null,true).page == Page.RECORDS)
        check(Campaign(Pilot(),null).page == Page.BASE)
    }

    @Test fun midBattleRoundTrip() {
        for (level in 3..4) {
            val pilot = Pilot(stage=level)
            val run = Campaign(pilot,null)
            val f = run.flight!!
            f.hp = 222f
            f.plane.x = 100f
            f.collect(Pack.WIDE)
            f.collect(Pack.BEAM)
            f.immune = 400
            repeat(152) { f.step() }
            f.trick(Trick.PARRY)
            run.navigate(Page.PAUSE)
            run.navigate(Page.BASE)
            val saved = run.checkpoint()
            val restored = Campaign(pilot.copy(),saved)
            check(restored.checkpoint() == saved)
            restored.launch(false,750f,2f)
            val g = restored.flight!!
            check(g.pilot === restored.pilot && g.pixelScale == 2f)
            check(g.enemies.all { it.parent == null || it.parent === g.boss })
            repeat(160) { g.step(); f.step() }
            check(run.checkpoint() == restored.checkpoint())
            check(pilot == restored.pilot)
        }
    }

    @Test fun winLossAndInvalidSave() {
        val pilot = Pilot(stage=3)
        val run = Campaign(pilot,null)
        run.flight!!.apply { score = 25; tick = 1800 }
        val next = Campaign(pilot,run.checkpoint())
        check(next.flight!!.level == 4 && next.flight!!.score == 25)
        next.flight!!.apply { score = 30; hp = 0f }
        val retry = Campaign(pilot,next.checkpoint())
        check(retry.flight!!.level == 4 && retry.flight!!.score == 25 && retry.flight!!.hp == 500f)
        val bad = retry.checkpoint()!!.dropLast(8)
        val fallback = Campaign(pilot,bad)
        check(fallback.flight!!.level == 4 && fallback.flight!!.score == 0)
    }
}
