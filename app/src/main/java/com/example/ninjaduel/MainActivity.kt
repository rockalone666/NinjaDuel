package com.example.ninjaduel

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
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
        val next = if (won) {
            if (game.currentLevel < GameData.MAX_LEVEL) "Level ${game.currentLevel + 1}"
            else "Level 1 (mulai lagi)"
        } else "Level ${game.currentLevel} (ulang)"
        val message = reward + "\n\nSebelum laga berikutnya ($next), atur dulu senjata, jurus, dan monster panggilanmu."
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Pilih Loadout") { _, _ -> startLoadoutWizard(won) }
            .show()
    }

    /** Alur wajib setelah tiap laga: Senjata -> Jurus -> Monster, baru laga dimulai. */
    private fun startLoadoutWizard(won: Boolean) {
        if (won) game.nextLevel() else game.retry()
        showLoadoutStep(0)
    }

    private fun showLoadoutStep(step: Int) {
        when (step) {
            0 -> showWeaponDialog { showLoadoutStep(1) }
            1 -> showJutsuDialog { showLoadoutStep(2) }
            else -> showBeastDialog { finishLoadout() }
        }
    }

    private fun finishLoadout() {
        binding.gameView.resetBattle()
        renderHud(buildHud())
        resultShown = false
        binding.gameView.resume()
        Toast.makeText(this, "Loadout siap — laga dimulai!", Toast.LENGTH_SHORT).show()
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

    /** Dialog kustom: ListView tinggi tetap, tidak menyusut di layar landscape. */
    private fun showItemPicker(
        title: String,
        hint: String,
        labels: List<String>,
        checked: Int,
        confirmLabel: String,
        onConfirm: (Int) -> Unit,
        onSkip: (() -> Unit)? = null
    ) {
        val view = layoutInflater.inflate(R.layout.dialog_loadout, null)
        view.findViewById<TextView>(R.id.tvLoadoutHint).text = hint
        val list = view.findViewById<ListView>(R.id.listLoadout)
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, labels)
        list.choiceMode = ListView.CHOICE_MODE_SINGLE
        val safeChecked = checked.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
        list.setItemChecked(safeChecked, true)
        list.setSelection(safeChecked)
        var picked = safeChecked
        list.setOnItemClickListener { _, _, position, _ -> picked = position }

        val builder = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(view)
            .setPositiveButton(confirmLabel) { _, _ -> onConfirm(picked) }
        if (onSkip != null) {
            builder.setNegativeButton("Lewati") { _, _ -> onSkip() }
            builder.setOnCancelListener { onSkip() }
        } else {
            builder.setNegativeButton("Batal", null)
        }
        builder.show()
    }

    private fun showWeaponDialog(onDone: (() -> Unit)? = null) {
        val wizard = onDone != null
        val owned = game.ownedWeaponIds()
        val list = mutableListOf(GameData.FISTS)
        list.addAll(GameData.WEAPONS.filter { owned.contains(it.id) })
        val labels = list.map { "${it.emoji} ${it.name} • DMG ${it.damage}${if (it.id == game.weaponId) " (dipakai)" else ""}" }
        // Hadiah level yang baru dikalahkan jadi pilihan default.
        val newestId = if (game.currentLevel in 2..11) GameData.WEAPONS.getOrNull(game.currentLevel - 2)?.id else null
        selectedWeapon = newestId?.takeIf { owned.contains(it) } ?: game.weaponId
        showItemPicker(
            title = if (wizard) "1/3 • Pilih Senjata" else "Senjata (Koleksi)",
            hint = "${list.size} senjata tersedia — pilih untuk laga berikutnya.",
            labels = labels,
            checked = list.indexOfFirst { it.id == selectedWeapon }.coerceAtLeast(0),
            confirmLabel = if (wizard) "Lanjut" else "Pakai",
            onConfirm = { i ->
                selectedWeapon = list[i].id
                game.selectWeapon(selectedWeapon)
                renderHud(buildHud())
                onDone?.invoke()
            },
            onSkip = if (wizard) ({ onDone?.invoke() ?: Unit }) else null
        )
    }

    private fun showJutsuDialog(onDone: (() -> Unit)? = null) {
        val wizard = onDone != null
        val owned = game.ownedJutsuIds()
        val list = mutableListOf(GameData.NO_JUTSU)
        list.addAll(GameData.JUTSUS.filter { owned.contains(it.id) })
        val labels = list.map { "${it.emoji} ${it.name}${if (it.chakraCost > 0) " • Chakra ${it.chakraCost}" else ""}${if (it.id == game.jutsuId) " (dipakai)" else ""}" }
        val newestId = if (game.currentLevel in 12..21) GameData.JUTSUS.getOrNull(game.currentLevel - 12)?.id else null
        selectedJutsu = newestId?.takeIf { owned.contains(it) } ?: game.jutsuId
        showItemPicker(
            title = if (wizard) "2/3 • Pilih Jurus" else "Jurus (Koleksi)",
            hint = "${list.size - 1} jurus tersedia — pilih untuk laga berikutnya.",
            labels = labels,
            checked = list.indexOfFirst { it.id == selectedJutsu }.coerceAtLeast(0),
            confirmLabel = if (wizard) "Lanjut" else "Pakai",
            onConfirm = { i ->
                selectedJutsu = list[i].id
                game.selectJutsu(selectedJutsu)
                renderHud(buildHud())
                onDone?.invoke()
            },
            onSkip = if (wizard) ({ onDone?.invoke() ?: Unit }) else null
        )
    }

    private fun showBeastDialog(onDone: (() -> Unit)? = null) {
        val wizard = onDone != null
        val owned = game.ownedBeastIds()
        val names = mutableListOf("🚫 Tidak memanggil")
        val ids = mutableListOf("")
        GameData.BEASTS.filter { owned.contains(it.id) }.forEach {
            names.add("${it.emoji} ${it.name} • ${it.tails} ekor")
            ids.add(it.id)
        }
        val newestId = if (game.currentLevel in 22..29) GameData.BEASTS.getOrNull(game.currentLevel - 22)?.id else null
        selectedBeast = newestId?.takeIf { owned.contains(it) } ?: game.beastId.ifBlank { null }
        showItemPicker(
            title = if (wizard) "3/3 • Pilih Monster Panggilan" else "Monster Jinak",
            hint = "${ids.size - 1} monster jinak tersedia — pilih untuk laga berikutnya.",
            labels = names,
            checked = ids.indexOf(selectedBeast ?: "").coerceAtLeast(0),
            confirmLabel = if (wizard) "Mulai Laga" else "Pakai",
            onConfirm = { i ->
                selectedBeast = ids[i]
                game.selectBeast(selectedBeast)
                renderHud(buildHud())
                onDone?.invoke()
            },
            onSkip = if (wizard) ({ onDone?.invoke() ?: Unit }) else null
        )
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
