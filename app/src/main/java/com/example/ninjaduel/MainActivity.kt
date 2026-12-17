package com.example.ninjaduel

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.ninjaduel.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var game: GameManager
    private lateinit var sound: SoundManager

    private var selectedWeaponIdInDialog: String = GameData.FISTS.id
    private var selectedJutsuIdInDialog: String = GameData.NO_JUTSU.id
    private var selectedBeastIdInDialog: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        game = GameManager(this)
        sound = SoundManager(this)

        binding.btnAttack.setOnClickListener { onAttack() }
        binding.btnJutsu.setOnClickListener { onJutsu() }
        binding.btnSummon.setOnClickListener { onSummon() }
        binding.btnHeal.setOnClickListener { onHeal() }
        binding.btnNext.setOnClickListener { onNext() }
        binding.btnChooseWeapon.setOnClickListener { showWeaponDialog() }
        binding.btnChooseJutsu.setOnClickListener { showJutsuDialog() }
        binding.btnChooseBeast.setOnClickListener { showBeastDialog() }
        binding.btnReset.setOnClickListener { confirmReset() }
        binding.switchSound.setOnCheckedChangeListener { _, isChecked -> sound.enabled = isChecked }

        binding.switchSound.isChecked = true
        render()
    }

    override fun onDestroy() {
        super.onDestroy()
        sound.release()
    }

    private fun onAttack() {
        animatePlayerAttack {
            val result = game.playerAttack()
            if (!result.ok) {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                return@animatePlayerAttack
            }
            sound.playAttack()
            animateEnemyHit()
            if (!result.battleEnded || !result.playerWon) animatePlayerHit()
            if (result.battleEnded) handleBattleEnd(result) else sound.playHit()
            render()
        }
    }

    private fun onJutsu() {
        animatePlayerJutsu {
            val result = game.playerUseJutsu()
            if (!result.ok) {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                return@animatePlayerJutsu
            }
            sound.playJutsu()
            animateEnemyHit(strong = true)
            if (!result.battleEnded || !result.playerWon) animatePlayerHit()
            if (result.battleEnded) handleBattleEnd(result) else sound.playHit()
            render()
        }
    }

    private fun onSummon() {
        animateSummon {
            val result = game.playerSummonBeast()
            if (!result.ok) {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                return@animateSummon
            }
            sound.playSummon()
            animateEnemyHit(strong = true)
            if (!result.battleEnded || !result.playerWon) animatePlayerHit()
            if (result.battleEnded) handleBattleEnd(result) else sound.playHit()
            render()
        }
    }

    private fun onHeal() {
        animateHeal {
            val result = game.playerHeal()
            if (!result.ok) {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                return@animateHeal
            }
            sound.playHeal()
            animatePlayerHit()
            if (result.battleEnded) handleBattleEnd(result) else sound.playHit()
            render()
        }
    }

    private fun onNext() {
        if (game.canAct()) {
            Toast.makeText(this, "Selesaikan pertarungan dulu.", Toast.LENGTH_SHORT).show()
            return
        }
        if (game.player.isAlive) {
            game.nextBattle()
        } else {
            game.retryBattle()
        }
        render()
    }

    private fun handleBattleEnd(result: TurnResult) {
        val title = if (result.playerWon) "Menang!" else "Kalah"
        if (result.playerWon) sound.playWin() else sound.playLose()

        val nextText = if (result.playerWon) {
            if (game.currentLevel >= GameData.LEVELS.size) "Kamu sudah menamatkan semua level! Kamu bisa lanjut mode siklus dari level 1 (koleksi tetap)."
            else "Siap lanjut ke level berikutnya."
        } else "Coba lagi level ini."

        val reward = result.rewardText?.let { "\n\nHadiah: $it" } ?: ""
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(result.message + reward + "\n\n" + nextText)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showWeaponDialog() {
        val weapons = game.ownedWeapons()
        val labels = weapons.map { w ->
            val marker = if (w.id == game.selectedWeaponId) " (dipakai)" else ""
            "${w.emoji} ${w.name} • DMG ${w.damage}$marker"
        }
        selectedWeaponIdInDialog = game.selectedWeaponId
        val checked = weapons.indexOfFirst { it.id == game.selectedWeaponId }.coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Pilih Senjata (Koleksi)")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, labels), checked) { _, which ->
                selectedWeaponIdInDialog = weapons[which].id
            }
            .setPositiveButton("Pakai") { _, _ ->
                game.selectWeapon(selectedWeaponIdInDialog)
                render()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showJutsuDialog() {
        val jutsus = game.ownedJutsus()
        val labels = jutsus.map { j ->
            val marker = if (j.id == game.selectedJutsuId) " (dipakai)" else ""
            val cost = if (j.chakraCost > 0) " • Chakra ${j.chakraCost}" else ""
            "${j.emoji} ${j.name} • DMG ${j.damage}$cost$marker"
        }
        selectedJutsuIdInDialog = game.selectedJutsuId
        val checked = jutsus.indexOfFirst { it.id == game.selectedJutsuId }.coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Pilih Jurus (Koleksi)")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, labels), checked) { _, which ->
                selectedJutsuIdInDialog = jutsus[which].id
            }
            .setPositiveButton("Pakai") { _, _ ->
                game.selectJutsu(selectedJutsuIdInDialog)
                render()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showBeastDialog() {
        val beasts = game.ownedBeasts()
        val names = mutableListOf("🚫 Tidak memanggil")
        val ids = mutableListOf("")
        beasts.forEach {
            names.add("${it.emoji} ${it.name} • DMG ${it.damage}")
            ids.add(it.id)
        }

        val current = game.selectedBeast()?.id ?: ""
        selectedBeastIdInDialog = current
        val checked = ids.indexOf(current).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Pilih Monster Jinak (Panggilan)")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, names), checked) { _, which ->
                selectedBeastIdInDialog = ids[which]
            }
            .setPositiveButton("Pakai") { _, _ ->
                game.selectBeast(selectedBeastIdInDialog.ifBlank { null })
                render()
            }
            .setNegativeButton("Batal", null)
            .setNeutralButton("Lepas") { _, _ ->
                game.selectBeast(null)
                render()
            }
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("Reset Progress?")
            .setMessage("Ini akan menghapus koleksi senjata, jurus, monster, dan kembali ke Level 1.")
            .setPositiveButton("Reset") { _, _ ->
                game.resetProgress()
                render()
                Toast.makeText(this, "Progress direset.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun render() {
        val p = game.player
        val e = game.enemy
        val level = game.currentLevelData()
        val beast = game.selectedBeast()

        binding.tvLevel.text = "Level ${level.level} / ${GameData.LEVELS.size}"
        binding.tvStats.text = "Menang: ${game.battlesWon} • Kalah: ${game.battlesLost} • Senjata: ${game.ownedWeapons().size}/${GameData.WEAPONS.size + 1} • Jurus: ${game.ownedJutsus().size}/${GameData.JUTSUS.size + 1} • Monster: ${game.ownedBeasts().size}/${GameData.BEASTS.size}"

        binding.tvReward.text = when (level.rewardType) {
            RewardType.WEAPON -> "Hadiah level ini: ${level.rewardWeapon?.emoji} ${level.rewardWeapon?.name}"
            RewardType.JUTSU -> "Hadiah level ini: ${level.rewardJutsu?.emoji} ${level.rewardJutsu?.name}"
            RewardType.BEAST -> "Hadiah level ini: Jinakkan ${level.rewardBeast?.emoji} ${level.rewardBeast?.name}"
        }

        binding.tvEnemyName.text = "👤 ${e.name}"
        val enemyJutsuText = e.jutsu?.let { " • Jurus: ${it.emoji} ${it.name}" } ?: ""
        binding.tvEnemyWeapon.text = "Senjata: ${e.weapon.emoji} ${e.weapon.name} (DMG ${e.weapon.damage})$enemyJutsuText"
        binding.barEnemyHp.max = e.maxHp
        binding.barEnemyHp.progress = e.hp
        binding.tvEnemyHp.text = "HP: ${e.hp} / ${e.maxHp}"

        binding.tvPlayerName.text = "🥷 Kamu"
        binding.tvPlayerWeapon.text = "Senjata: ${p.weapon.emoji} ${p.weapon.name} (DMG ${p.weapon.damage})"
        binding.tvPlayerJutsu.text = "Jurus: ${p.jutsu.emoji} ${p.jutsu.name}" + if (p.jutsu.chakraCost > 0) " (DMG ${p.jutsu.damage}, Chakra ${p.jutsu.chakraCost})" else ""
        binding.tvPlayerBeast.text = "Monster: " + (beast?.let { "${it.emoji} ${it.name} (DMG ${it.damage})" } ?: "—")
        binding.barPlayerHp.max = p.maxHp
        binding.barPlayerHp.progress = p.hp
        binding.tvPlayerHp.text = "HP: ${p.hp} / ${p.maxHp}"
        binding.barPlayerChakra.max = p.maxChakra
        binding.barPlayerChakra.progress = p.chakra
        binding.tvPlayerChakra.text = "Chakra: ${p.chakra} / ${p.maxChakra}"

        val battleOver = !p.isAlive || !e.isAlive
        binding.btnAttack.isEnabled = !battleOver
        binding.btnJutsu.isEnabled = !battleOver
        binding.btnSummon.isEnabled = !battleOver && beast != null && !p.summonUsed
        binding.btnHeal.isEnabled = !battleOver
        binding.btnNext.visibility = if (battleOver) View.VISIBLE else View.GONE
        binding.btnNext.text = if (!p.isAlive) "Coba Lagi" else if (game.currentLevel >= GameData.LEVELS.size) "Main Lagi (Siklus)" else "Lawan Berikutnya"

        binding.tvHint.text = when {
            !p.isAlive -> "Kamu kalah. Ganti senjata/jurus/monster lalu coba lagi."
            !e.isAlive -> "Menang! Klaim hadiah level ini, lalu lanjut."
            level.level <= 10 -> "Mode Level 1-10: kalahkan ninja musuh untuk mendapatkan alat ninja."
            level.level <= 20 -> "Mode Level 11-20: lawan ninja master dan menangkan jurus ninja."
            else -> "Mode Level 21-29: lawan monster berekor. Jika menang, monster jinak dan bisa dipanggil."
        }

        binding.tvLog.text = game.log.take(7).joinToString("\n\n")
    }

    // ---------- Animations ----------
    private fun animatePlayerAttack(onEnd: () -> Unit) {
        val move = ObjectAnimator.ofFloat(binding.cardPlayer, "translationX", 0f, 40f, -10f, 0f)
        move.duration = 220
        move.addListener(onEndListener(onEnd))
        move.start()
    }

    private fun animatePlayerJutsu(onEnd: () -> Unit) {
        val pulseX = ObjectAnimator.ofFloat(binding.cardPlayer, "scaleX", 1f, 1.05f, 1f)
        val pulseY = ObjectAnimator.ofFloat(binding.cardPlayer, "scaleY", 1f, 1.05f, 1f)
        val alpha = ObjectAnimator.ofFloat(binding.fxText, "alpha", 0f, 1f, 0f)
        binding.fxText.text = "💥 JUTSU!"
        val set = AnimatorSet()
        set.playTogether(pulseX, pulseY, alpha)
        set.duration = 350
        set.addListener(onEndListener(onEnd))
        set.start()
    }

    private fun animateSummon(onEnd: () -> Unit) {
        val beast = game.selectedBeast()
        binding.fxText.text = "${beast?.emoji ?: "🐾"} PANGGIL!"
        val alpha = ObjectAnimator.ofFloat(binding.fxText, "alpha", 0f, 1f, 0f)
        val scaleX = ObjectAnimator.ofFloat(binding.cardEnemy, "scaleX", 1f, 0.96f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.cardEnemy, "scaleY", 1f, 0.96f, 1f)
        val set = AnimatorSet()
        set.playTogether(alpha, scaleX, scaleY)
        set.duration = 450
        set.addListener(onEndListener(onEnd))
        set.start()
    }

    private fun animateHeal(onEnd: () -> Unit) {
        binding.fxText.text = "✨ FOKUS"
        val alpha = ObjectAnimator.ofFloat(binding.fxText, "alpha", 0f, 1f, 0f)
        val pulseX = ObjectAnimator.ofFloat(binding.cardPlayer, "scaleX", 1f, 1.04f, 1f)
        val pulseY = ObjectAnimator.ofFloat(binding.cardPlayer, "scaleY", 1f, 1.04f, 1f)
        val set = AnimatorSet()
        set.playTogether(alpha, pulseX, pulseY)
        set.duration = 350
        set.addListener(onEndListener(onEnd))
        set.start()
    }

    private fun animateEnemyHit(strong: Boolean = false) {
        val dx = if (strong) 28f else 16f
        val shake = ObjectAnimator.ofFloat(binding.cardEnemy, "translationX", 0f, -dx, dx, -dx / 2, 0f)
        shake.duration = if (strong) 260 else 180
        shake.start()
    }

    private fun animatePlayerHit() {
        val shake = ObjectAnimator.ofFloat(binding.cardPlayer, "translationX", 0f, -16f, 16f, -8f, 0f)
        shake.duration = 180
        shake.start()
    }

    private fun onEndListener(onEnd: () -> Unit): android.animation.Animator.AnimatorListener {
        return object : android.animation.Animator.AnimatorListener {
            override fun onAnimationStart(animation: android.animation.Animator) {}
            override fun onAnimationEnd(animation: android.animation.Animator) { onEnd() }
            override fun onAnimationCancel(animation: android.animation.Animator) { onEnd() }
            override fun onAnimationRepeat(animation: android.animation.Animator) {}
        }
    }
}
