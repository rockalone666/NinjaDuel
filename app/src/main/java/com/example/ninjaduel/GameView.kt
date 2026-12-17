package com.example.ninjaduel

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.jvm.Volatile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : SurfaceView(context, attrs, defStyleAttr), SurfaceHolder.Callback {

    private val holderRef = holder
    @Volatile private var running = false
    private var thread: Thread? = null
    private val gameLock = Any()

    lateinit var game: GameManager
    lateinit var sound: SoundManager
    var onHud: (Hud) -> Unit = {}
    var onResult: (won: Boolean, reward: String) -> Unit = { _, _ -> }
    @Volatile private var surfaceReady = false

    private var lastTime = 0L
    private var state = State.FIGHT

    private val player = Fighter(x = 180f, y = GameData.GROUND_Y - 120f, hp = 120, maxHp = 120, chakra = 60, maxChakra = 100, speed = 260f, isPlayer = true, emoji = "🥷")
    private var enemy = makeEnemy(GameData.level(1))
    private val projectiles = mutableListOf<Projectile>()
    private val particles = mutableListOf<Particle>()
    private var moveDir = 0f
    private var cameraX = 0f
    private var shake = 0f
    private var resultSent = false
    private var hudTimer = 0f

    private var invuln = 0f
    private var attackCooldown = 0f
    private var comboStep = 0
    private var comboTimer = 0f
    private var dodgeCooldown = 0f
    private var jutsuCooldown = 0f
    private var summonCooldown = 0f
    private var healCooldown = 0f
    private var summoned = false
    private var summonTimer = 0f
    private var attackFlash = 0f

    private var enemyCooldown = 0f
    private var enemyAction = 0f
    private var enemyJumpCooldown = 2f
    private var enemyVx = 0f

    private val platforms = mutableListOf<RectF>()
    private val bgPaint = Paint()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hpPaint = Paint()
    private val chakraPaint = Paint()

    enum class State { FIGHT, PAUSED, DONE }

    init {
        holderRef.addCallback(this)
        buildPlatforms(GameData.level(1).platformLayout)
    }

    fun setup(g: GameManager, s: SoundManager) {
        game = g
        sound = s
        resetBattle()
    }

    /** Horizontal input from analog/keyboard in range [-1, 1]. */
    fun setMove(dir: Float) { synchronized(gameLock) { moveDir = dir.coerceIn(-1f, 1f) } }

    /** Vertical analog: down (>0.55) triggers a one-way drop through platforms. */
    private var analogDropArmed = true
    fun setAimY(y: Float) {
        synchronized(gameLock) {
            if (state != State.FIGHT) return
            // tarik analog ke bawah = turun platform (edge trigger)
            if (y > 0.70f) {
                if (analogDropArmed) {
                    dropThrough()
                    analogDropArmed = false
                }
            } else if (y < 0.35f) {
                analogDropArmed = true
            }
        }
    }

    fun jump() { synchronized(gameLock) { if (state != State.FIGHT) return; if (player.onGround) { player.vy = -720f; player.onGround = false; sound.jump() } } }
    fun attack() {
        synchronized(gameLock) {
            if (state != State.FIGHT || attackCooldown > 0f) return
            comboStep = if (comboTimer > 0f) (comboStep + 1) % 3 else 0
            comboTimer = 0.7f
            attackCooldown = if (comboStep == 2) 0.46f else 0.28f
            val w = game.weapon()
            val dmg = w.damage + comboStep * 2
            val reach = w.reach + comboStep * 12
            attackFlash = 0.22f
            sound.swing()
            if (w.projectile) {
                spawnProjectile(player, true, dmg, reach.toFloat(), w.emoji, 560f)
            } else {
                val targetX = enemy.x + enemy.w / 2f
                val dist = abs(targetX - (player.x + player.w / 2f))
                if (dist <= reach && abs(player.y - enemy.y) < 140f) {
                    damageEnemy(dmg, "combo ${comboStep + 1}")
                }
            }
            burst(player.x + player.w / 2f, player.y + 30f, if (w.projectile) w.emoji else "💥", 4)
        }
    }

    fun useJutsu() {
        var toast: String? = null
        synchronized(gameLock) {
            if (state != State.FIGHT || jutsuCooldown > 0f) return
            val j = game.jutsu()
            if (j.id == GameData.NO_JUTSU.id) { toast = "Belum ada jurus. Menang level 11-20 untuk mendapat jurus."; return@synchronized }
            if (player.chakra < j.chakraCost) { toast = "Chakra kurang (${j.chakraCost} dibutuhkan)."; return@synchronized }
            player.chakra -= j.chakraCost
            jutsuCooldown = 1.2f
            sound.jutsu()
            spawnProjectile(player, true, j.damage + Random.nextInt(0, 5), 260f, j.emoji, j.speed)
            burst(player.x + player.w / 2f, player.y + 20f, j.emoji, 10)
        }
        toast?.let { msg -> (context as? Activity)?.runOnUiThread { android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show() } }
    }

    fun summon() {
        var toast: String? = null
        synchronized(gameLock) {
            if (state != State.FIGHT || summonCooldown > 0f) return
            val b = game.beast()
            if (b == null) { toast = "Belum ada monster jinak."; return@synchronized }
            if (summoned) { toast = "Monster sudah dipanggil di pertarungan ini."; return@synchronized }
            if (player.chakra < 25) { toast = "Chakra kurang untuk summon (25)."; return@synchronized }
            summoned = true
            summonTimer = 8f
            player.chakra -= 25
            sound.summon()
            damageEnemy(b.damage + b.tails * 2, "summon ${b.name}")
            burst(enemy.x + enemy.w / 2f, enemy.y + 20f, b.emoji, 18)
        }
        toast?.let { msg -> (context as? Activity)?.runOnUiThread { android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show() } }
    }

    fun heal() {
        var toast: String? = null
        synchronized(gameLock) {
            if (state != State.FIGHT || healCooldown > 0f) return
            healCooldown = 8f
            val healed = min(22, player.maxHp - player.hp)
            player.hp += healed
            player.chakra = min(player.maxChakra, player.chakra + 12)
            burst(player.x + player.w / 2f, player.y, "✨", 8)
            toast = "Fokus: +$healed HP, +12 Chakra"
        }
        toast?.let { msg -> (context as? Activity)?.runOnUiThread { android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show() } }
    }

    fun pause() { synchronized(gameLock) { if (state == State.FIGHT) state = State.PAUSED } }
    fun resume() { synchronized(gameLock) { if (state == State.PAUSED) state = State.FIGHT } }

    fun resetBattle() {
        synchronized(gameLock) {
            if (!::game.isInitialized) return
            val data = game.levelData()
            enemy = makeEnemy(data)
            buildPlatforms(data.platformLayout)
            player.x = 160f; player.y = GameData.GROUND_Y - player.h
            player.vy = 0f; player.hp = player.maxHp; player.chakra = 60
            projectiles.clear(); particles.clear()
            invuln = 0f; attackCooldown = 0f; comboStep = 0; comboTimer = 0f
            dodgeCooldown = 0f; jutsuCooldown = 0f; summonCooldown = 0f; healCooldown = 0f
            summoned = false; summonTimer = 0f; attackFlash = 0f
            enemyCooldown = 1f; enemyAction = 0f; enemyJumpCooldown = 2f; enemyVx = 0f
            cameraX = 0f; shake = 0f; resultSent = false; state = State.FIGHT
            analogDropArmed = true
            dropTimer = 0f
            updateHud(true)
        }
    }

    fun dodge() {
        synchronized(gameLock) {
            if (state != State.FIGHT || dodgeCooldown > 0f) return
            dodgeCooldown = 1.2f
            invuln = 0.45f
            player.vx = (if (moveDir != 0f) moveDir else -player.facing) * 620f
            burst(player.x + player.w / 2f, player.y + 40f, "💨", 8)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        lastTime = System.currentTimeMillis()
        surfaceReady = true
        running = true
        if (thread?.isAlive != true) {
            thread = Thread { loop() }.also { it.start() }
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        running = false
        var retry = true
        while (retry) {
            try { thread?.join(250); retry = false } catch (_: InterruptedException) {}
        }
    }

    private fun loop() {
        while (running) {
            val now = System.currentTimeMillis()
            val dt = min(0.033f, (now - lastTime) / 1000f)
            lastTime = now
            try {
                synchronized(gameLock) {
                    if (dt > 0) update(dt)
                    draw()
                }
            } catch (_: Exception) {
                // Hindari crash saat pause/reset cepat; frame berikutnya lanjut.
            }
            try { Thread.sleep(4) } catch (_: InterruptedException) {}
        }
    }

    private fun update(dt: Float) {
        if (state != State.FIGHT) return

        invuln = max(0f, invuln - dt)
        attackCooldown = max(0f, attackCooldown - dt)
        comboTimer = max(0f, comboTimer - dt)
        dodgeCooldown = max(0f, dodgeCooldown - dt)
        jutsuCooldown = max(0f, jutsuCooldown - dt)
        summonCooldown = max(0f, summonCooldown - dt)
        healCooldown = max(0f, healCooldown - dt)
        attackFlash = max(0f, attackFlash - dt)
        shake = max(0f, shake - dt * 40f)
        dropTimer = max(0f, dropTimer - dt)
        summonTimer = max(0f, summonTimer - dt)
        if (summonTimer <= 0f && summoned) summoned = false

        // Player physics
        player.vx = moveDir * player.speed
        if (moveDir > 0.1f) player.facing = 1f else if (moveDir < -0.1f) player.facing = -1f
        player.vy += 1900f * dt
        player.x += player.vx * dt
        player.y += player.vy * dt
        resolveGround(player)

        // Enemy AI
        enemyCooldown = max(0f, enemyCooldown - dt)
        enemyJumpCooldown = max(0f, enemyJumpCooldown - dt)
        val dx = (player.x + player.w / 2f) - (enemy.x + enemy.w / 2f)
        val dist = abs(dx)
        val dir = if (dx >= 0) 1f else -1f
        enemy.facing = dir

        when (game.levelData().enemyKind) {
            EnemyKind.NINJA -> {
                enemyVx = if (dist > 110f) dir * game.levelData().enemySpeed else 0f
                if (dist < 130f && enemyCooldown <= 0f) enemyMelee()
                if (dist > 420f && enemyCooldown <= 0f) enemyProjectile(520f)
            }
            EnemyKind.MASTER -> {
                enemyVx = if (dist > 300f) dir * game.levelData().enemySpeed else if (dist < 130f) -dir * 120f else 0f
                if (enemyCooldown <= 0f) {
                    if (dist < 150f) enemyMelee() else enemyProjectile(600f, game.levelData().enemyJutsu?.emoji ?: "🔥")
                }
            }
            EnemyKind.BEAST -> {
                enemyVx = if (dist > 120f) dir * game.levelData().enemySpeed else 0f
                if (enemyJumpCooldown <= 0f && player.onGround && dist < 420f) {
                    enemy.vy = -640f; enemy.onGround = false; enemyJumpCooldown = 2.6f
                }
                if (dist < 170f && enemyCooldown <= 0f) enemyMelee(1.25f)
                if (enemyCooldown <= 0f && Random.nextBoolean()) enemyProjectile(460f, "🔮")
            }
        }

        enemy.vy += 1900f * dt
        enemy.x += enemyVx * dt
        enemy.y += enemy.vy * dt
        resolveGround(enemy)

        // Projectiles
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.fromPlayer) {
                if (p.x in enemy.x..enemy.x + enemy.w && p.y in enemy.y..enemy.y + enemy.h) {
                    damageEnemy(p.dmg, "projectile")
                    burst(p.x, p.y, p.emoji, 6)
                    it.remove(); continue
                }
            } else {
                if (invuln <= 0f && p.x in player.x..player.x + player.w && p.y in player.y..player.y + player.h) {
                    damagePlayer(p.dmg)
                    burst(p.x, p.y, p.emoji, 6)
                    it.remove(); continue
                }
            }
            if (p.life <= 0f || p.x < cameraX - 200f || p.x > cameraX + GameData.WORLD_WIDTH + 200f) it.remove()
        }

        // Particles
        val pit = particles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.x += p.vx * dt; p.y += p.vy * dt; p.vy += 500f * dt; p.life -= dt
            if (p.life <= 0f) pit.remove()
        }

        // camera follow
        val scale = if (width > 0 && height > 0) min(width / GameData.WORLD_WIDTH, height / GameData.WORLD_HEIGHT) else 1f
        val visibleWorldWidth = (width / scale).coerceAtMost(GameData.WORLD_WIDTH)
        val target = (player.x + player.w / 2f) - visibleWorldWidth / 2f
        cameraX += (target - cameraX) * min(1f, dt * 6f)
        cameraX = cameraX.coerceIn(0f, (GameData.WORLD_WIDTH - visibleWorldWidth).coerceAtLeast(0f))

        hudTimer -= dt
        if (hudTimer <= 0f) { updateHud(false); hudTimer = 0.08f }
    }

    private fun enemyMelee(mult: Float = 1f) {
        enemyCooldown = if (game.levelData().enemyKind == EnemyKind.BEAST) 1.2f else 0.9f
        val dmg = (game.levelData().enemyDamage * mult).toInt() + Random.nextInt(0, 3)
        val dist = abs(player.x - enemy.x)
        if (dist < 170f * mult && invuln <= 0f) damagePlayer(dmg)
        burst(enemy.x + enemy.facing * 60f, enemy.y + 40f, "💥", 5)
    }

    private fun enemyProjectile(speed: Float, emoji: String = "🗡️") {
        enemyCooldown = if (game.levelData().enemyKind == EnemyKind.MASTER) 1.4f else 1.6f
        val dmg = game.levelData().enemyDamage + Random.nextInt(0, 4)
        spawnProjectile(enemy, false, dmg, 220f, emoji, speed)
        sound.swing()
    }

    private fun spawnProjectile(owner: Fighter, fromPlayer: Boolean, dmg: Int, radius: Float, emoji: String, speed: Float) {
        val px = owner.x + owner.w / 2f + owner.facing * (owner.w / 2f + 12f)
        val py = owner.y + 45f
        projectiles.add(Projectile(px, py, owner.facing * speed, 0f, dmg, radius, emoji, fromPlayer, 2.5f))
    }

    private fun damageEnemy(amount: Int, source: String) {
        enemy.hp = max(0, enemy.hp - amount)
        shake = 8f
        sound.hit()
        burst(enemy.x + enemy.w / 2f, enemy.y + 30f, "💢", 6)
        if (enemy.hp <= 0 && !resultSent) finishBattle(true, source)
    }

    private fun damagePlayer(amount: Int) {
        if (invuln > 0f || state == State.DONE) return
        player.hp = max(0, player.hp - amount)
        invuln = 0.3f
        shake = 6f
        sound.hit()
        if (player.hp <= 0 && !resultSent) finishBattle(false, "kalah")
    }

    private fun finishBattle(won: Boolean, source: String) {
        resultSent = true
        state = State.DONE
        val reward = if (won) game.onWin() else { game.onLose(); "Coba lagi dengan strategi berbeda." }
        if (won) sound.win() else sound.lose()
        (context as? Activity)?.runOnUiThread { onResult(won, "$source • $reward") }
    }

    private var dropTimer = 0f

    /** Drop through the current one-way platform (analog down). */
    fun dropThrough() {
        synchronized(gameLock) {
            if (!player.onGround || player.y + player.h >= GameData.GROUND_Y - 2f) return
            player.onGround = false
            player.y += 18f
            dropTimer = 0.18f
        }
    }

    private fun resolveGround(f: Fighter) {
        if (f.y + f.h >= GameData.GROUND_Y) {
            f.y = GameData.GROUND_Y - f.h; f.vy = 0f; f.onGround = true
        } else f.onGround = false

        val canLandOnPlatform = !(f.isPlayer && dropTimer > 0f)
        if (canLandOnPlatform) {
            for (p in platforms) {
                if (f.vy >= 0 && f.x + f.w > p.left && f.x < p.right && f.y + f.h >= p.top && f.y + f.h <= p.top + 20f) {
                    f.y = p.top - f.h; f.vy = 0f; f.onGround = true
                }
            }
        }
        f.x = f.x.coerceIn(0f, GameData.WORLD_WIDTH - f.w)
    }

    private fun buildPlatforms(layout: Int) {
        platforms.clear()
        when (layout) {
            0 -> {
                platforms.add(RectF(360f, 620f, 620f, 640f))
                platforms.add(RectF(820f, 560f, 1080f, 580f))
                platforms.add(RectF(1180f, 650f, 1450f, 670f))
            }
            1 -> {
                platforms.add(RectF(300f, 580f, 520f, 600f))
                platforms.add(RectF(680f, 660f, 940f, 680f))
                platforms.add(RectF(1080f, 560f, 1360f, 580f))
            }
            else -> {
                platforms.add(RectF(420f, 660f, 700f, 680f))
                platforms.add(RectF(860f, 600f, 1120f, 620f))
                platforms.add(RectF(1260f, 680f, 1510f, 700f))
            }
        }
    }

    private fun makeEnemy(data: LevelData): Fighter {
        val w = if (data.enemyKind == EnemyKind.BEAST) 110f else 74f
        val h = if (data.enemyKind == EnemyKind.BEAST) 110f else 120f
        val emoji = when (data.enemyKind) {
            EnemyKind.BEAST -> data.rewardBeast?.emoji ?: "👹"
            EnemyKind.MASTER -> "🥷"
            EnemyKind.NINJA -> "🥷"
        }
        return Fighter(
            x = 1240f, y = GameData.GROUND_Y - h,
            hp = data.enemyHp, maxHp = data.enemyHp,
            chakra = 100, maxChakra = 100,
            speed = data.enemySpeed, isPlayer = false,
            w = w, h = h,
            emoji = emoji
        )
    }

    private fun burst(x: Float, y: Float, emoji: String, count: Int) {
        repeat(count) {
            particles.add(Particle(x + Random.nextInt(-20, 20), y + Random.nextInt(-20, 20), Random.nextFloat() * 240f - 120f, -Random.nextFloat() * 260f, 0.35f + Random.nextFloat() * 0.4f, emoji))
        }
    }

    private fun updateHud(force: Boolean) {
        if (!::game.isInitialized) return
        onHud(Hud(
            level = game.currentLevel,
            maxLevel = GameData.MAX_LEVEL,
            playerHp = player.hp,
            playerMaxHp = player.maxHp,
            playerChakra = player.chakra.toInt(),
            playerMaxChakra = player.maxChakra,
            enemyHp = enemy.hp,
            enemyMaxHp = enemy.maxHp,
            enemyName = game.levelData().enemyName,
            weapon = game.weapon(),
            jutsu = game.jutsu(),
            beast = game.beast(),
            wins = game.wins,
            losses = game.losses,
            dodgeReady = dodgeCooldown <= 0f,
            jutsuReady = jutsuCooldown <= 0f && game.jutsu().id != GameData.NO_JUTSU.id && player.chakra >= game.jutsu().chakraCost
        ))
    }

    private fun draw() {
        val canvas = try { holderRef.lockCanvas() } catch (_: Exception) { null } ?: return
        if (!surfaceReady) {
            try { holderRef.unlockCanvasAndPost(canvas) } catch (_: Exception) {}
            return
        }
        try {
            val w = width.toFloat().coerceAtLeast(1f)
            val h = height.toFloat().coerceAtLeast(1f)
            val scale = min(w / GameData.WORLD_WIDTH, h / GameData.WORLD_HEIGHT)
            val offsetX = (w - GameData.WORLD_WIDTH * scale) / 2f
            val offsetY = (h - GameData.WORLD_HEIGHT * scale) / 2f
            val cam = cameraX
            val sh = shake
            canvas.save()
            canvas.drawColor(Color.rgb(14, 22, 38))
            val shakeX = if (sh > 0f) sh * (Random.nextFloat() - 0.5f) else 0f
            val shakeY = if (sh > 0f) sh * (Random.nextFloat() - 0.5f) * 0.6f else 0f
            canvas.translate(offsetX + shakeX, offsetY + shakeY)
            canvas.scale(scale, scale)
            canvas.translate(-cam, 0f)

            drawBackground(canvas)
            drawPlatforms(canvas)
            drawFighter(canvas, enemy, isEnemy = true)
            drawFighter(canvas, player, isEnemy = false)
            drawProjectiles(canvas)
            drawParticles(canvas)

            canvas.restore()
        } finally {
            try { holderRef.unlockCanvasAndPost(canvas) } catch (_: Exception) {}
        }
    }

    private fun drawBackground(c: Canvas) {
        bgPaint.color = Color.rgb(18, 30, 52)
        c.drawRect(0f, 0f, GameData.WORLD_WIDTH, GameData.GROUND_Y, bgPaint)
        bgPaint.color = Color.rgb(30, 20, 45)
        for (i in 0..7) {
            val x = i * 220f - (cameraX * 0.25f).toFloat() % 220f
            c.drawRect(x, 120f, x + 140f, GameData.GROUND_Y, bgPaint)
        }
        bgPaint.color = Color.rgb(75, 39, 55)
        c.drawRect(0f, GameData.GROUND_Y, GameData.WORLD_WIDTH, GameData.WORLD_HEIGHT, bgPaint)
        bgPaint.color = Color.rgb(120, 70, 70)
        c.drawRect(0f, GameData.GROUND_Y, GameData.WORLD_WIDTH, GameData.GROUND_Y + 10f, bgPaint)
    }

    private fun drawPlatforms(c: Canvas) {
        for (p in platforms) {
            fillPaint.color = Color.rgb(80, 95, 130)
            c.drawRoundRect(p, 8f, 8f, fillPaint)
            fillPaint.color = Color.rgb(140, 165, 210)
            c.drawRect(p.left, p.top, p.right, p.top + 6f, fillPaint)
        }
    }

    private fun drawFighter(c: Canvas, f: Fighter, isEnemy: Boolean) {
        val cx = f.x + f.w / 2f
        val cy = f.y + f.h / 2f
        fillPaint.color = if (isEnemy) Color.rgb(180, 60, 70) else Color.rgb(50, 110, 210)
        if (invuln > 0f && !isEnemy) fillPaint.alpha = 120 else fillPaint.alpha = 255
        c.drawRoundRect(RectF(f.x, f.y + 24f, f.x + f.w, f.y + f.h), 16f, 16f, fillPaint)
        fillPaint.alpha = 255
        fillPaint.color = Color.rgb(235, 220, 200)
        c.drawCircle(cx, f.y + 26f, 24f, fillPaint)
        fillPaint.color = Color.rgb(20, 25, 35)
        c.drawRect(cx - 26f, f.y + 8f, cx + 26f, f.y + 18f, fillPaint)
        // mata
        fillPaint.color = if (isEnemy) Color.rgb(255, 90, 90) else Color.rgb(120, 220, 255)
        val eyeX = cx + f.facing * 8f
        c.drawCircle(eyeX - 6f, f.y + 26f, 3f, fillPaint)
        c.drawCircle(eyeX + 6f, f.y + 26f, 3f, fillPaint)

        textPaint.color = Color.WHITE
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 34f
        c.drawText(f.emoji, cx, f.y - 6f, textPaint)

        // weapon / attack indicator
        if (!isEnemy && attackFlash > 0f) {
            strokePaint.color = Color.rgb(255, 220, 100)
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeWidth = 5f
            c.drawArc(RectF(cx - 90f, cy - 70f, cx + 90f, cy + 70f), if (f.facing > 0) -60f else 120f, 120f, false, strokePaint)
        }

        // HP mini bar
        val barW = f.w + 20f
        hpPaint.color = Color.rgb(20, 20, 25)
        c.drawRect(cx - barW / 2f, f.y - 54f, cx + barW / 2f, f.y - 44f, hpPaint)
        hpPaint.color = if (isEnemy) Color.rgb(235, 80, 80) else Color.rgb(80, 200, 120)
        c.drawRect(cx - barW / 2f, f.y - 54f, cx - barW / 2f + barW * (f.hp.toFloat() / f.maxHp), f.y - 44f, hpPaint)
    }

    private fun drawProjectiles(c: Canvas) {
        for (p in projectiles) {
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 34f
            c.drawText(p.emoji, p.x, p.y, textPaint)
        }
    }

    private fun drawParticles(c: Canvas) {
        for (p in particles) {
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 22f
            c.drawText(p.emoji, p.x, p.y, textPaint)
        }
    }

    data class Fighter(
        var x: Float, var y: Float,
        var hp: Int, val maxHp: Int,
        var chakra: Int, val maxChakra: Int,
        val speed: Float, val isPlayer: Boolean,
        var w: Float = 74f, var h: Float = 120f,
        var vx: Float = 0f, var vy: Float = 0f,
        var facing: Float = 1f,
        var onGround: Boolean = false,
        val emoji: String = ""
    )

    data class Projectile(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        val dmg: Int, val radius: Float,
        val emoji: String, val fromPlayer: Boolean,
        var life: Float
    )

    data class Particle(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var life: Float, val emoji: String
    )

    data class Hud(
        val level: Int,
        val maxLevel: Int,
        val playerHp: Int,
        val playerMaxHp: Int,
        val playerChakra: Int,
        val playerMaxChakra: Int,
        val enemyHp: Int,
        val enemyMaxHp: Int,
        val enemyName: String,
        val weapon: Weapon,
        val jutsu: Jutsu,
        val beast: Beast?,
        val wins: Int,
        val losses: Int,
        val dodgeReady: Boolean,
        val jutsuReady: Boolean
    )
}
