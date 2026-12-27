package dev.local.games.gtank

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ArenaTest {
    private val fields = Field.parse(File("src/main/assets/tank_maps.txt").readText())
    private val idle = IntArray(2)

    @Test fun restoreEveryModeAndMapWithoutReplayingElapsedTime() {
        for (mode in Mode.entries) for (index in fields.indices) {
            val original = arena(mode, index)
            val input = Controls()
            assertEquals(1875, loadBattle(original.checkpoint(1875), fields, 10)!!.second)
            repeat(77) { original.step(input) }
            original.tanks[0].shield = 15
            val data = original.checkpoint(0)!!
            val (copy, remaining) = loadBattle(data, fields, 10)!!
            assertEquals(0, remaining)
            assertEquals(data, copy.checkpoint(0))
            assertNull(loadBattle(data.dropLast(5), fields, 10))
            if (mode == Mode.TEAM) assertNull(loadBattle(data, fields, index))
            repeat(2000) { original.step(input); copy.step(input) }
            assertEquals(original.result, copy.result)
            assertEquals(original.checkpoint(0), copy.checkpoint(0))
            copy.result = "done"
            assertNull(copy.checkpoint(0))
        }
    }
    private fun arena(mode: Mode = Mode.DUEL, level: Int = 0) = Arena(mode,level,fields[level])

    private fun Arena.tick(input: IntArray) {
        val c = Controls()
        for (i in 0..1) if (input[i]!=0) c.key(i,input[i],true)
        repeat(STEPS) { step(c) }
    }

    @Test fun allMapsAreDistinctSymmetricAndConnected() {
        assertEquals(10,fields.map { it.tiles }.distinct().size)
        for (field in fields) {
            field.tiles.chunked(W).forEach { assertEquals(it,it.reversed()) }
            val paths = field.tiles.indices.filter { field.tiles[it] in GROUND }.toSet()
            val points = setOf(115,131,116,130,218,215,221,21,28,35)
            assertTrue(field.name,paths.containsAll(points))
            assertTrue(points.all { field.tiles[it]=='.' })
            assertTrue("marg".all { it in field.tiles })
            assertEquals(4,field.tiles.count { it=='s' })
            val seen=mutableSetOf(20)
            val queue=ArrayDeque<Int>()
            queue.add(20)
            while (queue.isNotEmpty()) {
                val p=queue.removeFirst()
                for (d in directions) {
                    val q=neighbor(p,d)
                    if (q in paths && seen.add(q)) queue.add(q)
                }
            }
            assertEquals(field.name,paths,seen)
        }
        assertEquals(-1,neighbor(18,1))
        assertEquals(-1,neighbor(19,-1))
    }

    @Test fun independentPointersAndCancel() {
        val b = arena()
        val c = Controls()
        c.press(b.tanks, 17, 2.5f, 6.5f)
        c.press(b.tanks, 9, 16.5f, 6.5f)
        c.press(b.tanks, 42, 16.5f, 6.5f)
        c.drag(17, 17f, 6f)
        c.drag(9, 1f, 6f)
        c.drag(42, 16f, 1f)
        assertTrue(c.aim(0,b.tanks[0]).x>0 && c.aim(1,b.tanks[1]).x<0)
        c.lift(17)
        assertEquals(0f,c.aim(0,b.tanks[0]).length)
        assertTrue(c.aim(1,b.tanks[1]).x<0)
        c.clear()
        assertEquals(0f,c.aim(1,b.tanks[1]).length)
        assertArrayEquals(intArrayOf(-1,-1),c.owners)
    }

    @Test fun dragStopsAtFingerAndReleasesOnDeath() {
        val b = arena()
        val c = Controls()
        c.press(b.tanks, 7, 9.5f, 6.5f)
        c.drag(7, 2.5f, 6.5f)
        assertEquals(-1,c.owners[0])
        c.press(b.tanks, 8, 2.8f, 6.5f)
        c.drag(8, 2.85f, 6.6f)
        repeat(10) { b.step(c) }
        assertEquals(2.55f,b.tanks[0].x,.001f)
        assertEquals(6.6f,b.tanks[0].y,.001f)
        c.drag(8, 2.8f, 4.5f)
        repeat(120) { b.step(c) }
        assertEquals(5*W+2,b.tanks[0].pos) // Steel at (2,4) blocks the drag.
        assertTrue(b.tanks[0].y in 5.42f..5.45f)
        c.drag(8, 1.8f, 5.5f)
        repeat(100) { b.step(c) }
        assertEquals(5*W+1,b.tanks[0].pos)
        assertEquals(0f,c.aim(0,b.tanks[0]).length,.001f)
        c.drag(8, .8f, 5.5f)
        assertTrue(c.aim(0,b.tanks[0]).x<0)
        b.tanks[0].hp = 0
        b.tanks[0].recovery = 60
        b.step(c)
        c.press(b.tanks, 10, 1.5f, 5.5f)
        assertEquals(-1,c.owners[0])
    }

    @Test fun touchOverridesKeyboardUntilReleaseAndPauseClearsBoth() {
        val b = arena()
        val c = Controls()
        c.key(0, 1, true)
        c.key(1, -1, true)
        c.key(0, W, true)
        assertEquals(Vector(1f,1f),c.aim(0,b.tanks[0]))
        c.key(0, W, false)
        c.press(b.tanks, 7, 2.5f, 6.5f)
        c.drag(7, 2.5f, 4.5f)
        assertEquals(Vector(0f,-2f),c.aim(0,b.tanks[0]))
        c.lift(7)
        assertTrue(c.aim(0,b.tanks[0]).x>0 && c.aim(1,b.tanks[1]).x<0)
        c.press(b.tanks, 9, 16.5f, 6.5f)
        c.clear()
        assertEquals(0f,c.aim(0,b.tanks[0]).length)
        assertArrayEquals(intArrayOf(-1,-1), c.owners)
    }

    @Test fun impactBurstsExpireAfterSixTicks() {
        val b = arena()
        repeat(4) { b.shots.add(Shot(1,116,1)) }
        b.tick(idle)
        assertTrue(b.bursts.any { it.x == 2.5f && it.large })
        b.tick(idle)
        assertTrue(b.bursts.any { it.x.toInt() == 15 && !it.large })
        repeat(5) { b.tick(idle) }
        assertTrue(b.bursts.isNotEmpty())
        b.tick(idle)
        assertTrue(b.bursts.isEmpty())
    }

    @Test fun parkedTanksKeepFiringAndBrickBreaks() {
        val b=arena()
        b.tick(idle)
        b.tick(idle)
        assertEquals('.',b.tiles[117])
        assertEquals(116,b.tanks[0].pos)
        assertEquals(0,b.shots.size)
        repeat(10) { b.tick(idle) }
        assertEquals(2,b.shots.size)
        repeat(300) { b.tick(idle) }
        assertEquals('#',b.tiles[123])
        assertEquals(2,b.tanks.size)
        assertNull(b.result)
    }

    @Test fun arbitraryHeadingMovesAndFiresWithoutSnapping() {
        val b=arena(Mode.TEAM)
        val c=Controls()
        val t=b.tanks[0]
        c.press(b.tanks,3,t.x,t.y)
        c.drag(3,t.x+1.2f,t.y-.5f)
        repeat(20) { b.step(c) }
        assertEquals(6.5f+.5f*12/13,t.x,.001f)
        assertEquals(11.5f-.5f*5/13,t.y,.001f)
        val shot=b.shots.first { it.team==0 }
        assertEquals(12f/13,shot.facing.x,.001f)
        assertEquals(-5f/13,shot.facing.y,.001f)
        c.lift(3)
        val stopped=Vector(t.x,t.y)
        repeat(100) { b.step(c) }
        assertEquals(stopped,Vector(t.x,t.y))
        assertEquals(shot.facing.x,t.facing.x,.001f)
        assertEquals(shot.facing.y,t.facing.y,.001f)
    }

    @Test fun turnsOnTheNextStepAndSlidesAlongSteel() {
        val b=arena()
        val t=b.tanks[0]
        val c=Controls()
        b.tiles[117]='#'
        c.press(b.tanks,4,t.x,t.y)
        c.drag(4,4.5f,5.5f)
        repeat(30) { b.step(c) }
        assertTrue(t.x in 2.55f..2.58f)
        // As the tank slides, the remaining vector points increasingly into the wall.
        assertTrue(t.y in 6.15f..6.25f)
        val x=t.x
        val y=t.y
        c.drag(4,x-.3f,y+.4f)
        b.step(c)
        assertEquals(x-.015f,t.x,.001f)
        assertEquals(y+.020f,t.y,.001f)
    }

    @Test fun allAnglesHaveTheSameSpeed() {
        for (degrees in 0 until 360 step 7) {
            val angle=Math.toRadians(degrees.toDouble())
            val dx=kotlin.math.cos(angle).toFloat()
            val dy=kotlin.math.sin(angle).toFloat()
            val b=arena(Mode.TEAM)
            val t=b.tanks[0]
            val c=Controls()
            c.press(b.tanks,1,t.x,t.y)
            c.drag(1,t.x+dx,t.y+dy)
            repeat(10) { b.step(c) }
            assertEquals(6.5f+.25f*dx,t.x,.001f)
            assertEquals(11.5f+.25f*dy,t.y,.001f)
        }
    }

    @Test fun obliqueShotsHitOffCentreAndCannotSkipSteel() {
        val b=arena()
        val t=b.tanks[1]
        t.x=7.25f; t.y=1.75f
        b.shots.add(Shot(0,5.25f,.25f,Vector(.8f,.6f)))
        repeat(6) { b.tick(idle) }
        assertEquals(3,t.hp)
        b.tiles[1*W+6]='#'
        b.shots.add(Shot(0,5.25f,.25f,Vector(.8f,.6f)))
        repeat(6) { b.tick(idle) }
        assertEquals(3,t.hp)
    }

    @Test fun waterStopsTracksButNotShots() {
        val b=arena()
        b.tiles[117]='~'
        b.tick(intArrayOf(1,0))
        assertEquals(116,b.tanks.first().pos)
        assertTrue(b.shots.any { it.pos==117 })
    }

    @Test fun tankDeathDoesNotEndDuelAndSpawnIsProtected() {
        val b=arena()
        repeat(4) { b.shots.add(Shot(1,116,1)) }
        b.tick(idle)
        assertEquals(0,b.tanks.first().hp)
        assertNull(b.result)
        repeat(60) { b.tick(idle) }
        assertEquals(4,b.tanks.first().hp)
        b.shots.add(Shot(1,b.tanks.first().pos,1))
        b.tick(idle)
        assertEquals(4,b.tanks.first().hp)
    }

    @Test fun enemyOrNeutralCanWinForOpponentAndSimultaneousHitsDraw() {
        for (team in listOf(0,2)) {
            val b=arena(if (team==0) Mode.DUEL else Mode.CHAOS)
            repeat(8) { b.shots.add(Shot(team,131,1)) }
            b.tick(idle)
            assertEquals("蓝方获胜",b.result)
            b.tick(idle)
            assertEquals(1,b.ticks)
        }
        val b=arena()
        repeat(8) { b.shots.add(Shot(0,131,1)); b.shots.add(Shot(1,115,-1)) }
        b.tick(idle)
        assertTrue(b.result!!.contains("平局"))
    }

    @Test fun tenStagesHaveCompleteReinforcementSchedulesAndNoFriendlyFire() {
        val totals=listOf(30,31,32,42,43,44,56,57,58,72)
        for (level in fields.indices) {
            val b=arena(Mode.TEAM,level)
            b.shots.add(Shot(0,218,1)); b.shots.add(Shot(0,221,1))
            b.tick(idle)
            assertEquals(HQ_ARMOR,b.bases.single().hp)
            assertEquals(4,b.tanks[1].hp)
            assertEquals(2,b.sent)
            var bosses=0
            while (b.result==null && b.ticks<6000) {
                assertTrue(b.tanks.size<=2+b.plan.cap)
                for (enemy in b.tanks.drop(2)) {
                    if (enemy.kind==Kind.BOSS) {
                        bosses++
                        assertEquals(b.plan.waves,b.wave)
                        assertEquals(b.plan.size(b.wave),b.sent)
                    }
                    repeat(enemy.hp) { b.shots.add(Shot(0,enemy.x,enemy.y,Vector(1f,0f))) }
                }
                b.tick(idle)
            }
            assertTrue("level $level",b.victory)
            assertEquals(totals[level],b.kills)
            assertEquals(b.plan.total,b.kills)
            assertEquals(if(level==9) 1 else 0,bosses)
            assertTrue("minimum wave duration",b.ticks>=1200)
        }
    }

    @Test fun incomingMarkersPredictGatesAndBaseHasOneSecondGrace() {
        val b=arena(Mode.TEAM)
        b.shots.add(Shot(2,218,W))
        repeat(20) { b.tick(idle) }
        b.shots.add(Shot(2,218,W))
        b.shots.add(Shot(2,218,W))
        b.tick(idle)
        assertEquals(HQ_ARMOR-2,b.bases.single().hp)
        assertTrue(b.guardingBase)
        repeat(30) { b.tick(idle) }
        assertFalse(b.guardingBase)
        assertEquals(2,b.batchSeconds)
        assertEquals(28,b.gate(0))
        assertTrue(b.pendingBatch>0)
        repeat(40) { b.tick(idle) }
        assertTrue(b.tanks.any { it.team==2 && it.home==28 })
    }

    @Test fun reinforcementCapAndBaseRecovery() {
        val b=arena(Mode.TEAM)
        b.tanks.forEach { it.cooldown=200 }
        repeat(100) { b.tick(idle) }
        assertEquals(3,b.sent)
        assertEquals(3,b.tanks.size-2)
        b.bases.single().hp=12
        while (!b.betweenWaves && b.ticks<800) {
            for (enemy in b.tanks.drop(2)) {
                repeat(enemy.hp) { b.shots.add(Shot(0,enemy.x,enemy.y,Vector(1f,0f))) }
            }
            b.tick(idle)
        }
        assertTrue(b.betweenWaves)
        b.tick(idle)
        assertEquals(16,b.bases.single().hp)
        repeat(79) { b.tick(idle) }
        assertEquals(2,b.wave)
        assertEquals(16,b.bases.single().hp)
    }

    @Test fun terrainChangesTravelRepairAndCover() {
        fun travel(tile: Char): Float {
            val b=arena()
            b.tiles[116]=tile
            b.tick(intArrayOf(-W,0))
            return 6.5f-b.tanks[0].y
        }
        assertEquals(.55f*travel('.'),travel('m'),.001f)
        assertEquals(1.55f*travel('.'),travel('a'),.001f)
        val b=arena()
        val t=b.tanks[0]
        b.tiles[t.pos]='r'
        t.hp=2
        repeat(19) { b.tick(idle) }
        assertEquals(2,t.hp)
        b.tick(idle)
        assertEquals(3,t.hp)
        b.tiles[t.pos]='g'
        repeat(2) { b.shots.add(Shot(1,t.pos,1)) }
        b.tick(idle)
        assertEquals(2,t.hp)
        repeat(80) { b.tick(idle) }
        assertEquals(0,t.cover)
    }

    @Test fun suppliesRotateStackExpireAndClearOnDeath() {
        val b=arena()
        val t=b.tanks[0]
        val item=b.supplies.first()
        val next=b.supplies.last()
        assertEquals(item.boost,b.supplies[1].boost)
        t.pos=item.pos
        b.tick(idle)
        assertEquals(1,b.pickups)
        assertTrue(t.active(Boost.RAPID))
        assertEquals(Boost.SPREAD,item.boost)
        assertEquals(4,t.cooldown)
        t.pos=next.pos
        b.tick(idle)
        assertTrue(t.active(Boost.SPREAD))
        repeat(4) { b.tick(idle) }
        assertEquals(3,b.shots.count { it.team==0 })
        t.pos=t.home
        repeat(195) { b.tick(idle) }
        assertFalse(t.active(Boost.RAPID))
        assertTrue(t.active(Boost.SPREAD))
        repeat(80) { b.tick(idle) }
        t.pos=item.pos
        b.tick(idle)
        assertEquals(3,b.pickups)
        repeat(4) { b.shots.add(Shot(1,t.pos,1)) }
        b.tick(idle)
        assertTrue(t.buffs.all { it==0 })
    }

    @Test fun supplyPairsAreMirroredAndShieldsExpireWithoutStacking() {
        for (level in fields.indices) {
            val b=arena(Mode.DUEL,level)
            for ((left,right) in b.supplies.chunked(2)) {
                assertEquals(left.pos/W,right.pos/W)
                assertEquals(W-1-left.pos%W,right.pos%W)
                assertEquals(left.boost,right.boost)
            }
        }
        val b=arena()
        val t=b.tanks[0]
        val item=b.supplies.first()
        item.boost=Boost.SHIELD
        t.pos=item.pos
        b.tick(idle)
        repeat(80) { b.tick(idle) }
        val other=b.supplies[1]
        other.boost=Boost.SHIELD
        t.pos=other.pos
        b.tick(idle)
        assertEquals(120,t.buffs[Boost.SHIELD.ordinal])
        repeat(120) { b.tick(idle) }
        assertFalse(t.invulnerable)
    }

    @Test fun shieldHeavyShotAndDash() {
        val b=arena()
        val t=b.tanks[0]
        val item=b.supplies.first()
        for (boost in listOf(Boost.SHIELD,Boost.DASH,Boost.POWER)) {
            item.boost=boost
            item.collect(t,0)
        }
        b.shots.add(Shot(1,t.pos,1))
        b.tick(intArrayOf(-W,0))
        assertEquals(4,t.hp)
        assertEquals(6.15f,t.y,.001f)
        assertEquals(2,b.shots.first { it.team==0 }.damage)
        b.shots.add(Shot(0,16.5f,6.5f,Vector(1f,0f),2))
        b.tick(idle)
        assertEquals(2,b.tanks[1].hp)
    }

    @Test fun lossTakesPrecedenceWhenTheLastWaveEnds() {
        val b=arena(Mode.TEAM)
        while (b.ticks<3000) {
            if (b.wave==b.plan.waves && b.sent==b.plan.size(b.wave)) {
                b.bases.single().hp=1
                b.shots.add(Shot(2,218,W))
            }
            for (enemy in b.tanks.drop(2)) {
                repeat(enemy.hp) { b.shots.add(Shot(0,enemy.x,enemy.y,Vector(1f,0f))) }
            }
            b.tick(idle)
            if (b.result!=null) break
        }
        assertEquals(b.plan.total,b.kills)
        assertFalse(b.victory)
        assertEquals("基地失守",b.result)
    }

    @Test fun chaosReinforcementsRespectCap() {
        val b=arena(Mode.CHAOS)
        repeat(159) { b.tick(idle) }
        assertEquals(2,b.tanks.size)
        b.tick(idle)
        assertEquals(4,b.tanks.size)
        repeat(4) { b.tanks.add(Tank(2,it,1,Kind.SCOUT)) }
        b.tanks.drop(2).forEachIndexed { i,t -> t.pos=i; t.wait=200; t.cooldown=200 }
        repeat(160) { b.tick(idle) }
        assertEquals(8,b.tanks.size)
    }

    @Test fun bothPlayersCanWinOnEveryMapUsingOnlyMovementAndAutoFire() {
        // Flank the stationary opponent via the clear outer lane and attack from behind.
        for (level in fields.indices) for (side in 0..1) {
            val b=arena(Mode.DUEL,level)
            val input=IntArray(2)
            val t=b.tanks[side]
            val edge=if (side==0) 18 else 0
            val c=Controls()
            c.press(b.tanks, 1, t.x, t.y)
            fun drive(p: Int) {
                c.drag(1,p%W+.5f,p/W+.5f)
                repeat(1500) {
                    if (c.aim(side,t).length<.001f) return
                    b.step(c)
                }
                fail("stuck on map $level, player $side, target $p")
            }
            val previous=mutableMapOf(t.pos to -1)
            val queue=ArrayDeque<Int>()
            queue.add(t.pos)
            while (queue.isNotEmpty()) {
                val p=queue.removeFirst()
                for (d in directions) {
                    val q=neighbor(p,d)
                    val flank = 6*W + if (side==0) 3 else 15
                    if (q<0 || q in previous || b.tiles[q] !in GROUND || (q/W>=6 && q!=flank)) continue
                    previous[q]=p
                    queue.add(q)
                }
            }
            val path=generateSequence(edge) { previous[it] }.takeWhile { it>=0 }.toList().reversed()
            assertEquals(t.pos,path.first())
            for (next in path.drop(1)) drive(next)
            drive(6*W+edge)
            input[side]=if (side==0) -1 else 1
            b.tick(input)
            repeat(150) { b.tick(idle) }
            assertEquals(if (side==0) "蓝方获胜" else "橙方获胜",b.result)
        }
    }

    @Test fun idleSimulationAcrossAllModes() {
        for (mode in Mode.entries) for (i in fields.indices) {
            val b=arena(mode,i)
            repeat(1200) {
                b.tick(idle)
                val active=b.tanks.filter { it.hp>0 }
                for ((j,t) in active.withIndex()) {
                    assertTrue(b.tiles[t.pos] in GROUND)
                    for (other in active.take(j)) {
                        assertTrue(kotlin.math.abs(t.x-other.x)>=.84f || kotlin.math.abs(t.y-other.y)>=.84f)
                    }
                }
            }
            if (mode==Mode.DUEL) assertEquals(2,b.tanks.size)
        }
    }
}
