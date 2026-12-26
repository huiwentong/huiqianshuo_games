package dev.local.games.gtank

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ArenaTest {
    private val fields = Field.parse(File("src/main/assets/tank_maps.txt").readText())
    private val idle = IntArray(2)
    private fun arena(mode: Mode = Mode.DUEL, level: Int = 0) = Arena(mode,level,fields[level])

    @Test fun allMapsAreDistinctSymmetricAndConnected() {
        assertEquals(10,fields.map { it.tiles }.distinct().size)
        for (field in fields) {
            field.tiles.chunked(W).forEach { assertEquals(it,it.reversed()) }
            val paths = field.tiles.indices.filter { field.tiles[it]=='.' }.toSet()
            val points = setOf(115,131,116,130,218,215,221,21,28,35)
            assertTrue(field.name,paths.containsAll(points))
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
        assertArrayEquals(intArrayOf(1,-1), c.update(b.tanks))
        c.lift(17)
        assertArrayEquals(intArrayOf(0,-1), c.update(b.tanks))
        c.clear()
        assertArrayEquals(idle,c.moves)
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
        assertArrayEquals(idle,c.update(b.tanks))
        c.drag(8, 2.8f, 4.5f)
        repeat(12) { b.tick(c.update(b.tanks)) }
        assertEquals(5*W+2,b.tanks[0].pos) // Steel at (2,4) blocks the drag.
        assertEquals(-W,c.moves[0])
        c.drag(8, 1.8f, 5.5f)
        repeat(10) { b.tick(c.update(b.tanks)) }
        assertEquals(5*W+1,b.tanks[0].pos)
        assertEquals(0,c.moves[0])
        c.drag(8, .8f, 5.5f)
        assertEquals(-1,c.update(b.tanks)[0])
        b.tanks[0].hp = 0
        assertEquals(0,c.update(b.tanks)[0])
        c.press(b.tanks, 10, 1.5f, 5.5f)
        assertEquals(-1,c.owners[0])
    }

    @Test fun touchOverridesKeyboardUntilReleaseAndPauseClearsBoth() {
        val b = arena()
        val c = Controls()
        c.key(0, 1, true)
        c.key(1, -1, true)
        c.key(0, W, true)
        assertArrayEquals(intArrayOf(W,-1), c.update(b.tanks))
        c.key(0, W, false)
        c.press(b.tanks, 7, 2.5f, 6.5f)
        c.drag(7, 2.5f, 4.5f)
        assertArrayEquals(intArrayOf(-W,-1), c.update(b.tanks))
        c.lift(7)
        assertArrayEquals(intArrayOf(1,-1), c.update(b.tanks))
        c.press(b.tanks, 9, 16.5f, 6.5f)
        c.clear()
        assertArrayEquals(idle, c.update(b.tanks))
        assertArrayEquals(intArrayOf(-1,-1), c.owners)
    }

    @Test fun impactBurstsExpireAfterSixTicks() {
        val b = arena()
        repeat(4) { b.shots.add(Shot(1,116,1)) }
        b.tick(idle)
        assertTrue(b.bursts.any { it.pos == 116 && it.large })
        assertTrue(b.bursts.any { it.pos == 129 && !it.large })
        repeat(5) { b.tick(idle) }
        assertTrue(b.bursts.isNotEmpty())
        b.tick(idle)
        assertTrue(b.bursts.isEmpty())
    }

    @Test fun parkedTanksKeepFiringAndBrickBreaks() {
        val b=arena()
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

    @Test fun tenStagesThreeWavesAndNoFriendlyFire() {
        for (level in fields.indices) {
            val b=arena(Mode.TEAM,level)
            b.shots.add(Shot(0,218,1)); b.shots.add(Shot(0,221,1))
            b.tick(idle)
            assertEquals(10,b.bases.single().hp)
            assertEquals(4,b.tanks[1].hp)
            for (wave in 1..3) {
                if (wave>1) repeat(60) { b.tick(idle) }
                assertEquals(wave,b.wave)
                assertEquals(4+level/3,b.tanks.size)
                assertEquals(level==9 && wave==3,b.tanks.any { it.kind==Kind.BOSS })
                for (enemy in b.tanks.drop(2)) {
                    enemy.wait=100
                    repeat(enemy.hp) { b.shots.add(Shot(0,enemy.pos,1)) }
                }
                b.tick(idle)
            }
            assertTrue(b.victory)
            assertEquals(3*(2+level/3),b.kills)
        }
    }

    @Test fun lossTakesPrecedenceWhenTheLastWaveEnds() {
        val b=arena(Mode.TEAM)
        b.wave=3
        b.bases.single().hp=1
        b.shots.add(Shot(2,218,W))
        b.tick(idle)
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
            fun drive(d: Int, stop: () -> Boolean) {
                input[side]=d
                repeat(150) {
                    if (stop()) return
                    b.tick(input)
                }
                fail("stuck on map $level, player $side")
            }
            val previous=mutableMapOf(t.pos to -1)
            val queue=ArrayDeque<Int>()
            queue.add(t.pos)
            while (queue.isNotEmpty()) {
                val p=queue.removeFirst()
                for (d in directions) {
                    val q=neighbor(p,d)
                    val flank = 6*W + if (side==0) 3 else 15
                    if (q<0 || q in previous || b.tiles[q]!='.' || (q/W>=6 && q!=flank)) continue
                    previous[q]=p
                    queue.add(q)
                }
            }
            val path=generateSequence(edge) { previous[it] }.takeWhile { it>=0 }.toList().reversed()
            assertEquals(t.pos,path.first())
            for (next in path.drop(1)) drive(next-t.pos) { t.pos==next }
            drive(W) { t.pos/W==6 }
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
                val active=b.tanks.filter { it.hp>0 }.map { it.pos }
                assertEquals(active.size,active.distinct().size)
                assertTrue(active.all { b.tiles[it]=='.' })
            }
            if (mode==Mode.DUEL) assertEquals(2,b.tanks.size)
        }
    }
}
