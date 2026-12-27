package dev.local.games.gskyfighter

import kotlin.math.*
import kotlin.random.Random
import org.junit.Test

class FlightTest {
    private fun game(level: Int = 1, seed: Int = 8) = Flight(Pilot(),640f,level,rng=Random(seed))

    @Test fun accelerationAndRelease() {
        val f = game()
        f.steer(180f,0f)
        repeat(21) { f.step() }
        check(f.speed == 315f)
        repeat(20) { f.step() }
        check(f.speed < 360f)
        f.step()
        check(f.speed == 360f)
        val y = f.plane.y
        f.step()
        check(abs(f.plane.y - (y-360f/60)) < .001f)
        f.release()
        f.step()
        check(f.speed == 0f && abs(f.plane.y - (y-360f/60)) < .001f)
    }

    @Test fun engineUpgradeAndContinuousDrag() {
        val f = game()
        f.pilot.balance = 1
        repeat(2) { f.pilot.buy(Upgrade.ENGINE) }
        check(f.pilot.balance == 0 && f.pilot.maxSpeed == 370)
        f.steer(180f,0f)
        repeat(42) { f.step() }
        check(f.speed == 370f)
        f.steer(180f,f.plane.y-1)
        repeat(3) { f.step() }
        val y = f.plane.y
        f.steer(180f,0f)
        f.step()
        check(abs(f.plane.y - (y-370f/60)) < .001f)
        f.steer(f.plane.x,f.plane.y)
        repeat(5) { f.step() }
        check(f.speed == 0f)
    }

    @Test fun planeArtFollowsActivePacks() {
        val tiles = listOf(0, 1, 2, 4, 3, 5, 6, 7)
        for (mask in tiles.indices) {
            val f = game()
            for (pack in Pack.entries) if ((mask and (1 shl pack.ordinal)) != 0) f.collect(pack)
            check(f.planeTile == tiles[mask])
            f.tick = 599
            f.step()
            check(f.planeTile == 0)
        }
    }

    @Test fun combatCues() {
        val f = game()
        val heard = mutableListOf<Cue>()
        f.onCue = { heard.add(it) }
        f.step()
        check(heard == listOf(Cue.SHOT))
        f.collect(Pack.BEAM)
        f.ultimate()
        check(heard == listOf(Cue.SHOT))
        f.immune = 0
        f.hp = 130f
        repeat(2) { f.shots.add(Shot(f.plane.x,f.plane.y,0f,0f,10f,false)) }
        f.step()
        check(heard == listOf(Cue.SHOT, Cue.HIT))
        f.enemies.add(Enemy(Kind.SCOUT, f.plane.x, 140f).apply { hp = 1f })
        f.step()
        check(heard == listOf(Cue.SHOT, Cue.HIT, Cue.BURST))
    }

    @Test fun wakeFollowsMotionAndResetsAtBlink() {
        val f = game()
        f.steer(330f, 200f)
        repeat(24) { f.step() }
        check(f.wake.drift(0) < 0 && f.wake.fall(0) > 1.9f)
        f.steer(20f, 560f)
        f.step()
        check(f.wake.drift(0) > 0 && f.wake.drift(1) < 0)
        f.release()
        repeat(JetWake.LENGTH) { f.step() }
        check(f.wake.size == JetWake.LENGTH)
        check((0 until f.wake.size).all { f.wake.drift(it) == 0f })
        f.shots.add(Shot(f.plane.x, f.plane.y, 0f, 0f, 1f, false))
        f.trick(Trick.BLINK)
        check(f.wake.size == 0)
        f.wake.record(999f, 999f)
        check(f.wake.fall(0) > 0f)
    }

    @Test fun gesturesWithinWindow() {
        fun swipe(dt: Long, vertical: Boolean): Trick? {
            val g = Gesture()
            return (0..4).map {
                val v = (it%2)*26f
                if (vertical) g.add(it*dt,0f,v) else g.add(it*dt,v,0f)
            }.last()
        }
        check(swipe(75,false) == Trick.DODGE)
        check(swipe(75,true) == Trick.BLINK)
        check(swipe(76,false) == null)
        val g = Gesture()
        check((0..16).map {
            val a = it*PI.toFloat()/8
            g.add(it*16L,30*cos(a),30*sin(a))
        }.contains(Trick.PARRY))
    }

    @Test fun shotCadenceAndGrowthCap() {
        val f = game()
        var fired = 0
        f.onCue = { if (it == Cue.SHOT) fired++ }
        repeat(60) { f.step() }
        check(fired == 3 && f.shots.any { it.friendly && it.damage == 10f })
        repeat(5) { f.collect(Pack.WIDE); f.collect(Pack.POWER) }
        check(f.columns == 4 && abs(f.damage*3*f.columns-100) < .001f)
        f.immune = 700
        repeat(600) { f.step() }
        check(f.columns == 1 && f.damage == 10f)
    }

    @Test fun latestPackAndSingleUse() {
        val f = game()
        f.collect(Pack.WIDE)
        f.collect(Pack.BEAM)
        check(f.laser && f.columns==2)
        f.ultimate()
        check(f.immune == 300 && f.skill == null)
        f.step()
        f.ultimate()
        check(f.immune == 299)
        f.collect(Pack.WIDE)
        f.ultimate()
        check(f.shots.count { it.damage==50f }==48)
    }

    @Test fun reflectAndBlink() {
        val f = game()
        val s = Shot(f.plane.x-2,f.plane.y-3,2f,3f,11f,false)
        f.shots.add(s)
        f.trick(Trick.PARRY)
        f.step()
        check(s.friendly && s.dx == -2f && s.dy == -3f && f.hp==500f)
        val rock = Enemy(Kind.ROCK,f.plane.x,f.plane.y)
        f.enemies.add(rock)
        f.trick(Trick.BLINK)
        check(rock.distance(f.plane.x,f.plane.y)>78)
    }

    @Test fun rockIgnoresParryButNotDodge() {
        val f = game()
        f.enemies.add(Enemy(Kind.ROCK,f.plane.x,f.plane.y))
        f.trick(Trick.PARRY)
        f.trick(Trick.DODGE)
        repeat(60) { f.step() }
        check(f.hp==500f && f.immune==0)
        f.enemies.add(Enemy(Kind.ROCK,f.plane.x,f.plane.y))
        f.trick(Trick.PARRY)
        f.step()
        check(f.done && !f.won)
    }

    @Test fun allThreeBossesAndRefill() {
        val seen = mutableSetOf<Kind>()
        for (i in 1..30) {
            val f = game(4,i)
            val b = checkNotNull(f.boss)
            if (!seen.add(b.kind)) continue
            val carrier = b.kind == Kind.CARRIER
            check(f.enemies.size == if(carrier) 6 else 4)
            f.collect(Pack.POWER)
            f.ultimate()
            f.immune = 1000
            repeat(if(carrier) 59 else 179) { f.step() }
            check(f.enemies.single() === b)
            check(f.shots.none { !it.friendly } == carrier)
            f.step()
            check(f.enemies.size==2)
            val old = f.score
            b.hp=1f
            f.shots.add(Shot(b.x,b.y,0f,-1f,10f,true))
            f.step()
            check(f.won && f.score==old+b.kind.points)
        }
        check(seen.size==3)
    }

    @Test fun independentExpiryAndLaserTracking() {
        val f = game()
        f.immune = 1000
        f.collect(Pack.POWER)
        check(f.damage == 20f)
        repeat(120) { f.step() }
        f.collect(Pack.POWER)
        f.collect(Pack.BEAM)
        val target = Enemy(Kind.HUNTER,f.plane.x,220f,300f)
        val other = Enemy(Kind.SCOUT,25f,150f)
        f.enemies.addAll(listOf(target,other))
        f.shots.clear()
        repeat(6) { f.step() }
        check(abs(target.hp-90f)<.01f && other.hp==50f)
        repeat(474) { f.step() }
        check(f.laser && f.damage==20f)
        repeat(120) { f.step() }
        check(!f.laser && f.damage==10f)
    }

    @Test fun hunterLocksOnAndStays() {
        val f = game()
        val hunter = Enemy(Kind.HUNTER,20f,120f,160f)
        f.enemies.add(hunter)
        f.immune=1200
        repeat(20) { f.step() }
        check(!hunter.tracking && hunter.x == 20f)
        repeat(360) { f.shots.clear(); f.step() }
        check(hunter.tracking && hunter in f.enemies)
        check(hunter.distance(f.plane.x,f.plane.y)<150f)
    }

    @Test fun bankTraversesAllPosesAndCenters() {
        val f = game()
        f.steer(343f,f.plane.y)
        val poses = mutableListOf(0)
        repeat(36) { f.step(); poses.add(f.maneuver.bank) }
        f.steer(17f,f.plane.y)
        repeat(32) { f.step(); poses.add(f.maneuver.bank) }
        check(poses.toSet() == (-12..12).toSet())
        check(poses.zipWithNext().all { (a,b) -> abs(a-b) <= 1 })
        f.release()
        repeat(12) { f.step() }
        check(f.maneuver.bank == 0)
    }

    @Test fun diagonalFlightCombinesBankAndExhaustOrBrake() {
        val f = game()
        f.steer(280f,150f)
        repeat(36) { f.step() }
        val m = f.maneuver
        check(m.bank > 0 && m.thrust > .8f && !m.braking)
        f.steer(90f,560f)
        val frames = mutableSetOf<Int>()
        repeat(24) {
            f.step()
            check(m.thrust == 0f && m.braking)
            frames.add(m.canopyFrame(f.tick))
        }
        check(m.bank < 0 && frames == (0..5).toSet())
        f.steer(200f,100f)
        f.step()
        check(!m.braking && m.thrust > 0f)
        f.shots.add(Shot(f.plane.x,f.plane.y,0f,0f,10f,false))
        f.trick(Trick.BLINK)
        check(!m.braking && m.bank == 0 && m.thrust == 0f)
    }

    @Test fun harderWavesAndHealthScaleTogether() {
        val stages = listOf(1,2,3,5,9,15).map { game(it) }
        for (f in stages) {
            f.immune = 2000
            repeat(420) { f.shots.clear(); f.step() }
            check(f.enemies.first().maxHp == 50f + 3*(f.level-1))
            check(f.enemies.all { it.maxHp == it.kind.healthAt(f.level) })
        }
        check(stages.zipWithNext().all { (a,b) ->
            b.waveInterval < a.waveInterval && b.killTarget > a.killTarget && b.enemies.size >= a.enemies.size
        })
        check(stages.last().enemies.size > stages.first().enemies.size)
        val four = game(4)
        val eight = game(8)
        check(eight.boss!!.maxHp > four.boss!!.maxHp && eight.enemies.size == four.enemies.size + 1)
        check(eight.enemies.all { it.hp == it.maxHp })
    }

    @Test fun campaignWithAutomaticFire() {
        var carried = 0
        val pilot = Pilot()
        for (stage in 1..12) {
            val f = Flight(pilot,640f,stage,carried,Random(stage))
            f.immune = 7200
            // Track descending targets, then return to the boss lane.
            repeat(7200) {
                if (!f.done) {
                    val x = f.boss?.x ?: f.enemies.lastOrNull { it.kind == Kind.SCOUT && it.y < 290f }?.x
                    if (x != null) f.steer(x,530f)
                    if (f.skill == Pack.POWER) f.ultimate()
                    f.step()
                }
            }
            check(f.won && f.score >= carried) { "stage $stage, kills ${f.kills}, score ${f.score}" }
            check(f.bossRound == (stage % 4 == 0))
            check(f.score == pilot.balance && f.score == pilot.record)
            carried = f.score
        }
        check(pilot.stage == 12)
    }

    @Test fun killsNotSurvivalOrPoints() {
        val f = game()
        f.tick = 1799
        repeat(8) { f.collect(Pack.POWER) }
        f.enemies.add(Enemy(Kind.SCOUT,10f,680f))
        f.enemies.add(Enemy(Kind.ROCK,80f,140f))
        f.step()
        check(f.kills == 0 && !f.done && f.score > f.killTarget)
        repeat(f.killTarget - 1) { f.enemies.add(Enemy(Kind.HUNTER,100f,128f)) }
        f.ultimate()
        f.step()
        check(!f.done && f.kills == 5 && f.enemies.single().kind == Kind.ROCK)
        f.enemies.add(Enemy(Kind.SCOUT,160f,200f))
        f.shots.add(Shot(160f,200f,0f,0f,50f,true))
        f.step()
        check(f.won && f.kills == 6)
        val score = f.score
        f.step()
        check(f.kills == 6 && f.score == score)
    }

    @Test fun permanentUpgrade() {
        val p=Pilot()
        val next=Flight(p,640f,2,12)
        next.collect(Pack.POWER)
        next.collect(Pack.WIDE)
        check(p.record==14 && p.stage==2 && p.balance==2)
        p.buy(Upgrade.ARMOR)
        p.buy(Upgrade.POWER)
        p.buy(Upgrade.ARMOR)
        check(p.balance==0 && p.maxHp==520 && p.factor==1.02f)
    }
}
