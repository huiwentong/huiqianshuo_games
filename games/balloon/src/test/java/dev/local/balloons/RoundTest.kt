package dev.local.balloons

import kotlin.random.Random

fun main() {
    val session = Round(Random(84)).apply {
        profile.wins = 3
        reset()
        balls.first { it.kind != Kind.BOMB }.let { check(tap(it.x,it.y) != null) }
        repeat(245) { tick(1f / 60) }
        check(bird?.kind == Kind.LUCK)
        check(tap(bird!!.x, bird!!.y) == Kind.LUCK)
        tick(.5f)
    }
    val record = session.profile.encode()
    val data = checkNotNull(session.checkpoint())
    val continued = Round.load(record, data)
    check(continued.screen == Screen.PAUSE && continued.bonus > 0 && continued.treats.isNotEmpty())
    continued.tick(1f)
    check(continued.checkpoint() == data)
    continued.resume()
    continued.tick(.1f)
    check(continued.bonus < session.bonus)
    check(Round.load(record, data.dropLast(4)).screen == Screen.HOME)
    check(Round.load(null, data).screen == Screen.HOME)
    check(Round.load(record, null).level == 4L)

    check(cards.filter { it.kind.side==Side.FRIEND }.map { it.kind }.toSet()==
        setOf(Kind.BIRD,Kind.CLOCK,Kind.LUCK,Kind.FLASH))
    check(Kind.entries.filter { it.side==Side.DANGER }.toSet()==
        setOf(Kind.BOMB,Kind.BAD,Kind.BURST))
    val g = Round(Random(1234))
    check(g.screen == Screen.LOBBY)
    g.menu(Screen.HOME)
    val home=g.balls.first()
    check(g.tap(home.x,home.y)==Kind.BASIC && g.score==0L)
    g.reset()
    g.pause()
    g.tick(200f)
    check(g.remaining==85L && g.tap(200f,200f)==null)
    g.resume()
    g.balls.clear()
    fun add(x:Float,k:Kind) {
        g.balls += Balloon(0,x,240f,40f,50f,0f,1,k,false)
    }
    add(50f,Kind.RAINBOW)
    add(110f,Kind.BOMB)
    add(180f,Kind.HEART)
    add(230f,Kind.STAR)
    check(g.tap(50f,240f)==Kind.RAINBOW && g.score==6L && g.balls.single().kind==Kind.BOMB)
    check(g.tap(110f,240f)==Kind.BOMB && g.score==0L && g.bombs==1)
    val explosion = g.bursts.single()
    check(explosion.penalty && explosion.lostStars==6L && explosion.message.contains("−6"))
    g.pause()
    g.tick(3f)
    check(explosion.progress==0f && g.bursts.single()===explosion)
    g.resume()
    add(160f,Kind.STAR)
    check(g.tap(160f,240f)==Kind.STAR && g.score==3L && explosion.lostStars==6L)
    add(80f,Kind.BOMB)
    check(g.tap(80f,240f)==Kind.BOMB && g.bursts.single().lostStars==3L)
    add(80f,Kind.BOMB)
    check(g.tap(80f,240f)==Kind.BOMB && g.score==0L && g.bombs==3)
    check(g.bursts.single().lostStars==0L && g.bursts.single().message=="小心炸弹！")
    repeat(90) { g.tick(.05f) }
    check(g.bursts.isEmpty())
    val bird = checkNotNull(g.bird)
    val x=bird.x
    g.tick(.1f)
    check(x!=bird.x && g.tap(bird.x,bird.y)==Kind.BIRD && g.score==10L && g.bird==null)
    check(g.bursts.last().message=="星星 +10")
    g.pause()
    val t=g.time
    g.tick(1f)
    check(g.time==t && g.bursts.last().age==0f)
    g.resume()
    g.tick(.9f)
    check(g.bursts.isEmpty())
    g.tick(85f)
    check(g.screen==Screen.LOST && g.tap(110f,240f)==null && g.profile.attempts==1L)
    g.reset()
    check(g.level==1L && g.remaining==85L)
    g.tick(84.96f)
    g.balls.clear()
    repeat(10) {
        add(180f,Kind.STAR)
        check(g.tap(180f,240f)==Kind.STAR)
    }
    g.tick(1f)
    check(g.screen==Screen.WON && g.profile.wins==1L)
    val p=Profile()
    p.restore(g.profile.encode())
    check(p.unlocked==2L && p.history.size==2 && p.birds==1L && p.bombs==3L && p.stars==40L)
    g.reset()
    check(g.level==2L && g.goal==33L)
    fun debut(k:Kind): Round {
        val model=Round(Random(45))
        model.profile.wins=cards.first {it.kind==k}.unlock-1
        model.reset()
        model.tick(4f)
        check(model.bird?.kind==k)
        return model
    }
    fun Round.catch() {
        val b=checkNotNull(this.bird)
        check(tap(b.x,b.y)==b.kind)
        check(this.bird==null && bursts.last().b===b && bursts.last().message.isNotEmpty())
        check(bursts.last().penalty==(b.kind.side==Side.DANGER))
    }
    val clock=debut(Kind.CLOCK)
    val marked = debut(Kind.CLOCK)
    val friend = checkNotNull(marked.bird)
    val edge = friend.markX(marked.width)+friend.markRadius
    check(kotlin.math.hypot(edge-friend.x,friend.markY-friend.y)>friend.r*1.2f)
    check(marked.tap(edge,friend.markY)==Kind.CLOCK && marked.extra==3L)
    val seconds=clock.remaining
    clock.catch()
    check(clock.remaining==seconds+3)
    val bad=debut(Kind.BAD)
    bad.balls.clear()
    repeat(2) {
        bad.balls+=Balloon(0,50f,160f,40f,50f,0f,1,Kind.STAR,false)
        check(bad.tap(50f,160f)==Kind.STAR)
    }
    bad.catch()
    check(bad.score==1L && bad.bursts.last().lostStars==5L)
    val empty=debut(Kind.BAD)
    empty.balls.clear()
    val warningBird = checkNotNull(empty.bird)
    check(empty.tap(warningBird.markX(empty.width)+warningBird.markRadius,warningBird.markY)==null)
    empty.catch()
    check(empty.score==0L && empty.bursts.last().message=="小心坏坏鸟！")
    // A valuable balloon near the player's lane is the first target. Tapping a
    // different balloon while the warning is visible must not redirect the dive.
    val block=Round(Random(88))
    block.profile.wins=2
    block.reset()
    block.balls.clear()
    val safe = Balloon(1,190f,430f,38f,0f,0f,2,Kind.BASIC,true)
    val prize = Balloon(2,282f,430f,38f,0f,0f,1,Kind.STAR,false)
    block.balls.addAll(listOf(safe,prize))
    block.tick(4f)
    val blocker = checkNotNull(block.bird)
    check(blocker.kind==Kind.BAD && blocker.r>=safe.r*1.9f)
    // The balloon continues to sway horizontally after its centre is locked.
    check(block.badAimX==prize.base && block.badAimY==prize.y)
    val start = blocker.x
    block.tick(.3f)
    check(block.tap(safe.x,safe.y)==Kind.BASIC)
    val warning = block.badWindup
    block.pause()
    block.tick(5f)
    check(block.badWindup==warning && block.tap(prize.x,prize.y)==null)
    block.resume()
    block.tick(.33f)
    check(blocker.x==start && block.badWindup>0f)
    repeat(32) { block.tick(.04f) }
    check(blocker.x==prize.base && blocker.y==prize.y)
    check(block.score==1L && block.tap(prize.x,prize.y)==Kind.BAD)
    check(block.score==0L && block.bursts.last().message=="星星 −1")
    check(block.tap(prize.x,prize.y)==Kind.STAR && block.score==3L)
    for(lanes in 4..5) {
        val avoid=Round(Random(lanes))
        avoid.lanes=lanes
        avoid.width=lanes*100f
        avoid.height=if(lanes==4) 800f else 660f
        avoid.profile.wins=2
        avoid.reset()
        var warnings=0
        repeat(250) {
            val wasAiming=avoid.badWindup>0f
            avoid.tick(.05f)
            avoid.bird?.let { b ->
                if (!wasAiming && avoid.badWindup>0f) warnings++
                check(b.x in b.r..avoid.width-b.r && b.y in 79f+b.r..avoid.height-b.r)
            }
        }
        check(warnings>=2 && avoid.bird==null && avoid.badWindup==0f && avoid.score==0L)
    }
    val blast=debut(Kind.BURST)
    blast.balls.clear()
    blast.balls+=Balloon(0,50f,180f,40f,0f,0f,1,Kind.STAR,false)
    check(blast.tap(50f,180f)==Kind.STAR)
    val sweptBomb=Balloon(0,50f,180f,40f,0f,0f,1,Kind.BOMB,false)
    blast.balls+=sweptBomb
    blast.catch()
    check(blast.score==3L && blast.bombs==0 && blast.balls.isEmpty())
    check(blast.bursts.single { it.b===sweptBomb }.collateral)
    check(blast.bursts.single { it.penalty }.b.kind==Kind.BURST)
    check(blast.bursts.all { it.lostStars==0L })
    blast.tick(1.3f)
    check(blast.bursts.isEmpty() && blast.score==3L)
    val luck=debut(Kind.LUCK)
    val pos=luck.balls.map{it.x to it.y}
    luck.catch()
    luck.tick(1f)
    check(luck.bonus==4f && luck.treats.size==21)
    for(b in luck.treats.toList()) check(luck.tap(luck.tx(b),luck.ty(b))==Kind.BASIC)
    check(luck.treats.size==21 && luck.score==21L)
    luck.pause()
    luck.tick(10f)
    luck.resume()
    luck.tick(4f)
    check(luck.bonus==0f && luck.elapsed==4.0 && luck.balls.map{it.x to it.y}==pos)
    luck.tick(1f)
    check(luck.elapsed==5.0)
    val flash=debut(Kind.FLASH)
    val orig=flash.bird!!.x
    flash.tick(.99f)
    check(flash.bird!!.x==orig)
    flash.tick(.03f)
    check(flash.bird!!.x!=orig)
    flash.catch()
    flash.tick(1f)
    check(flash.screen==Screen.WON && flash.instant && flash.profile.unlocked==7L)
    val longGame=Round(Random(12))
    longGame.profile.wins=999999
    longGame.reset()
    check(longGame.goal==3000027L && longGame.budget==4000081L)
    fun Round.countFlashes(steps: Int, dt: Float): Int {
        var count = 0
        repeat(steps) {
            val previous = this.bird
            tick(dt)
            if (this.bird !== previous && this.bird?.kind == Kind.FLASH) count++
        }
        return count
    }
    check(longGame.countFlashes(6000,.05f)<=1)
    // Sample full rounds with multiple deck refills. A missed flash must never return.
    val sample = Round(Random(501))
    var seen = 0
    for (level in 1L..1006L) {
        sample.profile.wins = level-1
        sample.reset()
        val flashes = sample.countFlashes(36,6.1f)
        when {
            level < 6 -> check(flashes == 0)
            level == 6L -> check(flashes == 1)
            else -> {
                check(flashes in 0..1)
                seen += flashes
            }
        }
    }
    println("Flash appeared in $seen/1000 post-debut rounds")
    check(seen in 160..240)
    for(c in cards) check(longGame.flightSpeed(c.kind)>clock.flightSpeed(c.kind))
    check(longGame.flightSpeed(Kind.LUCK)==longGame.flightSpeed(Kind.BIRD))
    for (lanes in 4..5) for (level in listOf(1L,4L,6L,10L,31L,100L)) {
        val model=Round(Random(987))
        model.lanes=lanes
        model.width=lanes*100f
        model.height=if(lanes==4) 820f else 665f
        var passed=0
        var worst=0
        repeat(100) {
            model.profile.wins=level-1
            model.reset()
            var frames=0
            while(model.screen==Screen.PLAY) {
                model.tick(.05f)
                if(++frames%20==0) {
                    val b=model.balls.filter { it.kind==Kind.BASIC && it.y in 120f..model.height-45 &&
                        (model.bird?.distance(it.x,it.y) ?: 100f)>78f }.minByOrNull { it.y }
                    if(b!=null) model.tap(b.x,b.y)
                }
            }
            if(model.screen==Screen.WON) passed++
            worst=maxOf(worst,model.profile.history.first().seconds)
            check(model.birds==0 && model.bombs==0)
        }
        println("lanes=$lanes level=$level wins=$passed/100 slowest=$worst budget=${model.budget}")
        check(passed>=95 && model.profile.history.size==100)
    }
    println("PASS")
}

