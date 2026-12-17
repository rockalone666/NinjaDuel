package com.example.ninjaduel

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.ninjaduel.databinding.ActivityMainBinding
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var game: GameManager
    private lateinit var sound: SoundManager

    private var selectedWeapon = GameData.FISTS.id
    private var selectedJutsu = GameData.NO_JUTSU.id
    private var selectedBeast: String? = null
    private var resultShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        game = GameManager(this)
        sound = SoundManager(this)
        binding.gameView.setup(game, sound)
        binding.gameView.onHud = { hud -> runOnUiThread { renderHud(hud) } }
        binding.gameView.onResult = { won, reward -> showResult(won, reward) }

        bindControls()
        renderHud(buildHud())

        binding.btnGear.setOnClickListener { showGearMenu() }
        binding.btnReset.setOnClickListener { confirmReset() }
        binding.switchSound.setOnCheckedChangeListener { _, checked -> sound.enabled = checked }
    }

    private fun bindControls() {
        // Virtual analog (kiri bawah): horizontal halus + vertikal (atas/bawah)
        var analogJumpArmed = true
        binding.joystick.onMove = { x, y ->
            binding.gameView.setMove(x)
            binding.gameView.setAimY(y)
            // analog atas = lompat (edge trigger agar tidak auto lompat terus)
            if (y < -0.72f) {
                if (analogJumpArmed) {
                    binding.gameView.jump()
                    analogJumpArmed = false
                }
            } else if (y > -0.35f) {
                analogJumpArmed = true
            }
        }

        // Tombol aksi utama / skill (kanan bawah) - multi-touch aman (view terpisah)
        binding.btnJump.setOnClickListener { binding.gameView.jump() }
        binding.btnAttack.setOnClickListener { binding.gameView.attack() }
        binding.btnDodge.setOnClickListener { binding.gameView.dodge() }
        binding.btnJutsu.setOnClickListener { binding.gameView.useJutsu() }
        binding.btnSummon.setOnClickListener { binding.gameView.summon() }
        binding.btnHeal.setOnClickListener { binding.gameView.heal() }
        binding.btnNextInfo.setOnClickListener { showLevelInfo() }

        binding.btnPause.setOnClickListener {
            if (binding.btnPause.text == "Pause") {
                binding.gameView.pause()
                binding.btnPause.text = "Resume"
                binding.overlayPause.visibility = View.VISIBLE
            } else {
                binding.gameView.resume()
                binding.btnPause.text = "Pause"
                binding.overlayPause.visibility = View.GONE
            }
        }
    }

    private fun showResult(won: Boolean, reward: String) {
        if (resultShown) return
        resultShown = true
        binding.gameView.pause()
        val title = if (won) "Menang!" else "Kalah!"
        val message = reward + if (won) "\n\nLanjut ke level berikutnya atau ganti loadout dulu." else "\n\nCoba lagi, ganti senjata/jurus/monster jika perlu."
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton(if (won) "Lanjut" else "Coba Lagi") { _, _ ->
                if (won) game.nextLevel()
                game.retry()
                binding.gameView.resetBattle()
                resultShown = false
                binding.gameView.resume()
            }
            .setNeutralButton("Ganti Loadout") { _, _ ->
                game.retry()
                binding.gameView.resetBattle()
                resultShown = false
                binding.gameView.resume()
                showGearMenu()
            }
            .show()
    }

    private fun showGearMenu() {
        val options = arrayOf("Senjata", "Jurus", "Monster Jinak")
        AlertDialog.Builder(this)
            .setTitle("Pilih Loadout")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showWeaponDialog()
                    1 -> showJutsuDialog()
                    2 -> showBeastDialog()
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showWeaponDialog() {
        val list = mutableListOf(GameData.FISTS)
        list.addAll(GameData.WEAPONS.filter { game.weapons.contains(it.id) })
        val labels = list.map { "${it.emoji} ${it.name} • DMG ${it.damage}${if (it.id == game.weaponId) " (dipakai)" else ""}" }
        selectedWeapon = game.weaponId
        val checked = list.indexOfFirst { it.id == selectedWeapon }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Senjata (Koleksi)")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, labels), checked) { _, i -> selectedWeapon = list[i].id }
            .setPositiveButton("Pakai") { _, _ -> game.selectWeapon(selectedWeapon); renderHud(buildHud()) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showJutsuDialog() {
        val list = mutableListOf(GameData.NO_JUTSU)
        list.addAll(GameData.JUTSUS.filter { game.jutsus.contains(it.id) })
        val labels = list.map { "${it.emoji} ${it.name}${if (it.chakraCost > 0) " • Chakra ${it.chakraCost}" else ""}${if (it.id == game.jutsuId) " (dipakai)" else ""}" }
        selectedJutsu = game.jutsuId
        val checked = list.indexOfFirst { it.id == selectedJutsu }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Jurus (Koleksi)")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, labels), checked) { _, i -> selectedJutsu = list[i].id }
            .setPositiveButton("Pakai") { _, _ -> game.selectJutsu(selectedJutsu); renderHud(buildHud()) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showBeastDialog() {
        val names = mutableListOf("🚫 Tidak memanggil")
        val ids = mutableListOf("")
        GameData.BEASTS.filter { game.beasts.contains(it.id) }.forEach {
            names.add("${it.emoji} ${it.name} • ${it.tails} ekor")
            ids.add(it.id)
        }
        selectedBeast = game.beastId.ifBlank { null }
        val checked = ids.indexOf(game.beastId).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Monster Jinak")
            .setSingleChoiceItems(ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, names), checked) { _, i -> selectedBeast = ids[i] }
            .setPositiveButton("Pakai") { _, _ -> game.selectBeast(selectedBeast); renderHud(buildHud()) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showLevelInfo() {
        val d = game.levelData()
        val reward = when (d.rewardType) {
            RewardType.WEAPON -> "Hadiah: ${d.rewardWeapon?.emoji} ${d.rewardWeapon?.name}"
            RewardType.JUTSU -> "Hadiah: ${d.rewardJutsu?.emoji} ${d.rewardJutsu?.name}"
            RewardType.BEAST -> "Hadiah: Jinakkan ${d.rewardBeast?.emoji} ${d.rewardBeast?.name}"
        }
        AlertDialog.Builder(this)
            .setTitle("Level ${d.level}")
            .setMessage("Musuh: ${d.enemyName}\nHP Musuh: ${d.enemyHp}\n$reward\n\nKontrol: gerak kiri/kanan, lompat, serang, dodge, jurus, summon monster, fokus.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("Reset Progress?")
            .setMessage("Koleksi senjata, jurus, monster, dan level akan kembali ke awal.")
            .setPositiveButton("Reset") { _, _ ->
                game.reset()
                binding.gameView.resetBattle()
                renderHud(buildHud())
                Toast.makeText(this, "Progress direset", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun buildHud(): GameView.Hud = GameView.Hud(
        level = game.currentLevel,
        maxLevel = GameData.MAX_LEVEL,
        playerHp = 120,
        playerMaxHp = 120,
        playerChakra = 60,
        playerMaxChakra = 100,
        enemyHp = game.levelData().enemyHp,
        enemyMaxHp = game.levelData().enemyHp,
        enemyName = game.levelData().enemyName,
        weapon = game.weapon(),
        jutsu = game.jutsu(),
        beast = game.beast(),
        wins = game.wins,
        losses = game.losses,
        dodgeReady = true,
        jutsuReady = false
    )

    private fun renderHud(h: GameView.Hud) {
        binding.tvLevel.text = "LEVEL ${h.level}/${h.maxLevel}"
        binding.tvStage.text = when {
            h.level <= 10 -> "ALAT NINJA"
            h.level <= 20 -> "JURUS NINJA"
            else -> "MONSTER BEREKOR"
        }
        binding.tvRecord.text = "W ${h.wins} • L ${h.losses}"
        binding.tvEnemyName.text = h.enemyName
        binding.tvEnemyHp.text = "${h.enemyHp}/${h.enemyMaxHp}"
        binding.barEnemy.progress = max(1, (h.enemyHp.toFloat() / h.enemyMaxHp * 100).toInt())
        binding.tvPlayerHp.text = "${h.playerHp}/${h.playerMaxHp}"
        binding.barHp.progress = max(1, (h.playerHp.toFloat() / h.playerMaxHp * 100).toInt())
        binding.tvChakra.text = "${h.playerChakra}/${h.playerMaxChakra}"
        binding.barChakra.progress = max(1, (h.playerChakra.toFloat() / h.playerMaxChakra * 100).toInt())
        binding.tvWeapon.text = "${h.weapon.emoji} ${h.weapon.name}"
        binding.tvJutsu.text = "${h.jutsu.emoji} ${h.jutsu.name}"
        binding.tvBeast.text = h.beast?.let { "${it.emoji} ${it.name}" } ?: "—"

        binding.btnDodge.isEnabled = h.dodgeReady
        binding.btnJutsu.isEnabled = h.jutsuReady
        binding.btnSummon.isEnabled = h.beast != null
    }

    override fun onPause() {
        super.onPause()
        binding.gameView.pause()
    }

    override fun onResume() {
        super.onResume()
        if (!resultShown) binding.gameView.resume()
    }

    // Kompatibilitas keyboard (WASD / Arrow) untuk testing/emulator
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.repeatCount ?: 0 > 0) {
            // cegah spam lompat saat tombol ditahan
            if (keyCode == KeyEvent.KEYCODE_W || keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_SPACE) return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> { binding.gameView.setMove(-1f); return true }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> { binding.gameView.setMove(1f); return true }
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SPACE -> { binding.gameView.jump(); return true }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> { binding.gameView.dropThrough(); return true }
            KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_Z -> { binding.gameView.attack(); return true }
            KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_X -> { binding.gameView.useJutsu(); return true }
            KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_C -> { binding.gameView.summon(); return true }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> { binding.gameView.dodge(); return true }
            KeyEvent.KEYCODE_H -> { binding.gameView.heal(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> { binding.gameView.setMove(0f); return true }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        sound.release()
    }
}
