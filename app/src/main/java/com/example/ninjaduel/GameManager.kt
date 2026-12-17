package com.example.ninjaduel

import android.content.Context
import kotlin.random.Random

class GameManager(context: Context) {
    private val prefs = context.getSharedPreferences("ninja_duel_prefs", Context.MODE_PRIVATE)

    var currentLevel: Int = prefs.getInt(KEY_LEVEL, 1).coerceIn(1, GameData.LEVELS.size)
        private set

    val ownedWeaponIds: MutableSet<String> =
        prefs.getStringSet(KEY_OWNED_WEAPONS, mutableSetOf(GameData.FISTS.id))?.toMutableSet()
            ?: mutableSetOf(GameData.FISTS.id)

    val ownedJutsuIds: MutableSet<String> =
        prefs.getStringSet(KEY_OWNED_JUTSUS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()

    val ownedBeastIds: MutableSet<String> =
        prefs.getStringSet(KEY_OWNED_BEASTS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()

    var selectedWeaponId: String = prefs.getString(KEY_SELECTED_WEAPON, GameData.FISTS.id) ?: GameData.FISTS.id
        private set

    var selectedJutsuId: String = prefs.getString(KEY_SELECTED_JUTSU, GameData.NO_JUTSU.id) ?: GameData.NO_JUTSU.id
        private set

    var selectedBeastId: String = prefs.getString(KEY_SELECTED_BEAST, "") ?: ""
        private set

    var battlesWon: Int = prefs.getInt(KEY_WINS, 0)
        private set

    var battlesLost: Int = prefs.getInt(KEY_LOSSES, 0)
        private set

    var player: FighterState = createPlayer()
        private set

    var enemy: EnemyState = createEnemyForLevel(currentLevel)
        private set

    val log = mutableListOf<String>()

    init {
        normalizeSelections()
        player.weapon = GameData.weaponById(selectedWeaponId)
        player.jutsu = GameData.jutsuById(selectedJutsuId)
        addLog("Level $currentLevel dimulai. Lawan: ${enemy.name} ${enemy.weapon.emoji}")
        addLog(rewardHint(GameData.levelByNumber(currentLevel)))
    }

    fun currentLevelData(): LevelData = GameData.levelByNumber(currentLevel)

    fun ownedWeapons(): List<Weapon> {
        val list = mutableListOf(GameData.FISTS)
        list.addAll(GameData.WEAPONS.filter { ownedWeaponIds.contains(it.id) })
        return list
    }

    fun ownedJutsus(): List<Jutsu> {
        val list = mutableListOf(GameData.NO_JUTSU)
        list.addAll(GameData.JUTSUS.filter { ownedJutsuIds.contains(it.id) })
        return list
    }

    fun ownedBeasts(): List<Beast> {
        return GameData.BEASTS.filter { ownedBeastIds.contains(it.id) }
    }

    fun selectedBeast(): Beast? = if (selectedBeastId.isBlank()) null else GameData.beastById(selectedBeastId)

    fun selectWeapon(id: String): Boolean {
        if (!ownedWeaponIds.contains(id)) return false
        selectedWeaponId = id
        player.weapon = GameData.weaponById(id)
        saveMeta()
        addLog("Kamu memakai senjata ${player.weapon.emoji} ${player.weapon.name}.")
        return true
    }

    fun selectJutsu(id: String): Boolean {
        if (id != GameData.NO_JUTSU.id && !ownedJutsuIds.contains(id)) return false
        selectedJutsuId = id
        player.jutsu = GameData.jutsuById(id)
        saveMeta()
        addLog("Kamu menyiapkan jurus ${player.jutsu.emoji} ${player.jutsu.name}.")
        return true
    }

    fun selectBeast(id: String?): Boolean {
        val newId = id ?: ""
        if (newId.isNotBlank() && !ownedBeastIds.contains(newId)) return false
        selectedBeastId = newId
        saveMeta()
        val b = selectedBeast()
        addLog(if (b == null) "Kamu tidak memanggil monster." else "Kamu menyiapkan ${b.emoji} ${b.name} untuk dipanggil.")
        return true
    }

    fun canAct(): Boolean = player.isAlive && enemy.isAlive

    fun playerAttack(): TurnResult {
        if (!canAct()) return TurnResult(false, "Pertarungan sudah selesai.")
        val dmg = rollDamage(player.weapon.damage, critChance = 15)
        enemy.takeDamage(dmg)
        val sb = StringBuilder()
        sb.append("Kamu menyerang dengan ${player.weapon.emoji} ${player.weapon.name} (-$dmg HP).")
        gainChakra(8)
        if (!enemy.isAlive) return winBattle(sb)
        enemyTurn(sb)
        return finalizeTurn(sb)
    }

    fun playerUseJutsu(): TurnResult {
        if (!canAct()) return TurnResult(false, "Pertarungan sudah selesai.")
        val j = player.jutsu
        if (j.id == GameData.NO_JUTSU.id) return TurnResult(false, "Kamu belum memilih jurus.")
        if (player.chakra < j.chakraCost) return TurnResult(false, "Chakra tidak cukup untuk ${j.name} (${j.chakraCost} dibutuhkan).")

        player.chakra -= j.chakraCost
        val dmg = rollDamage(j.damage, critChance = 20)
        enemy.takeDamage(dmg)
        val sb = StringBuilder()
        sb.append("Kamu memakai jurus ${j.emoji} ${j.name}! (-$dmg HP, -${j.chakraCost} chakra)")
        if (!enemy.isAlive) return winBattle(sb)
        enemyTurn(sb)
        return finalizeTurn(sb)
    }

    fun playerSummonBeast(): TurnResult {
        if (!canAct()) return TurnResult(false, "Pertarungan sudah selesai.")
        val beast = selectedBeast() ?: return TurnResult(false, "Kamu belum memiliki/memilih monster jinak.")
        if (player.summonUsed) return TurnResult(false, "Monster hanya bisa dipanggil sekali per pertarungan.")
        if (player.chakra < 20) return TurnResult(false, "Chakra tidak cukup untuk memanggil monster (butuh 20).")

        player.summonUsed = true
        player.chakra -= 20
        val dmg = rollDamage(beast.damage, critChance = 15)
        enemy.takeDamage(dmg)
        val sb = StringBuilder()
        sb.append("Kamu memanggil ${beast.emoji} ${beast.name}! Serangan dahsyat (-$dmg HP, -20 chakra)")
        if (!enemy.isAlive) return winBattle(sb)
        enemyTurn(sb)
        return finalizeTurn(sb)
    }

    fun playerHeal(): TurnResult {
        if (!canAct()) return TurnResult(false, "Pertarungan sudah selesai.")
        val heal = Random.nextInt(12, 20)
        val before = player.hp
        player.heal(heal)
        val healed = player.hp - before
        gainChakra(10)
        val sb = StringBuilder()
        sb.append("Kamu fokus memulihkan tenaga (+$healed HP, +chakra).")
        enemyTurn(sb)
        return finalizeTurn(sb)
    }

    fun nextBattle() {
        if (currentLevel < GameData.LEVELS.size) {
            currentLevel++
        } else {
            // tamat, mulai lagi dari level 1 tapi koleksi tetap
            currentLevel = 1
        }
        resetForBattle()
        saveMeta()
        addLog("Level $currentLevel dimulai. Lawan: ${enemy.name} ${enemy.weapon.emoji}")
        addLog(rewardHint(currentLevelData()))
    }

    fun retryBattle() {
        resetForBattle()
        addLog("Ulangi level $currentLevel. Lawan: ${enemy.name}.")
    }

    fun resetProgress() {
        currentLevel = 1
        battlesWon = 0
        battlesLost = 0
        ownedWeaponIds.clear(); ownedWeaponIds.add(GameData.FISTS.id)
        ownedJutsuIds.clear()
        ownedBeastIds.clear()
        selectedWeaponId = GameData.FISTS.id
        selectedJutsuId = GameData.NO_JUTSU.id
        selectedBeastId = ""
        player = createPlayer()
        enemy = createEnemyForLevel(currentLevel)
        log.clear()
        saveMeta()
        addLog("Progress direset. Mulai dari Level 1 dengan tangan kosong.")
    }

    private fun enemyTurn(sb: StringBuilder) {
        // musuh jurus (level 11+) kadang memakai jurus
        val useJutsu = enemy.jutsu != null && Random.nextInt(100) < 35
        val dmg = if (useJutsu) {
            rollDamage(enemy.jutsu!!.damage, critChance = 15)
        } else {
            rollDamage(enemy.weapon.damage, critChance = 10)
        }
        player.takeDamage(dmg)
        if (useJutsu) {
            sb.append("\n${enemy.name} memakai jurus ${enemy.jutsu!!.emoji} ${enemy.jutsu!!.name}! (-$dmg HP)")
        } else {
            sb.append("\n${enemy.name} menyerang dengan ${enemy.weapon.emoji} ${enemy.weapon.name}. (-$dmg HP)")
        }
    }

    private fun winBattle(sb: StringBuilder): TurnResult {
        battlesWon++
        val levelData = currentLevelData()
        val rewardText = grantReward(levelData)
        sb.append("\nKamu menang! $rewardText")
        addLog(sb.toString())
        saveMeta()
        return TurnResult(
            ok = true,
            message = sb.toString(),
            battleEnded = true,
            playerWon = true,
            rewardText = rewardText
        )
    }

    private fun finalizeTurn(sb: StringBuilder): TurnResult {
        if (!player.isAlive) {
            battlesLost++
            sb.append("\nKamu kalah! Coba lagi dan atur strategi/senjata/jurus.")
            addLog(sb.toString())
            saveMeta()
            return TurnResult(true, sb.toString(), battleEnded = true, playerWon = false)
        }
        addLog(sb.toString())
        return TurnResult(true, sb.toString())
    }

    private fun grantReward(level: LevelData): String {
        return when (level.rewardType) {
            RewardType.WEAPON -> {
                val w = level.rewardWeapon!!
                val isNew = ownedWeaponIds.add(w.id)
                if (isNew) "Kamu mendapatkan senjata ${w.emoji} ${w.name}." else "Hadiah ${w.name} sudah ada di koleksi."
            }
            RewardType.JUTSU -> {
                val j = level.rewardJutsu!!
                val isNew = ownedJutsuIds.add(j.id)
                if (isNew) "Kamu mempelajari jurus ${j.emoji} ${j.name}." else "Jurus ${j.name} sudah kamu kuasai."
            }
            RewardType.BEAST -> {
                val b = level.rewardBeast!!
                val isNew = ownedBeastIds.add(b.id)
                if (selectedBeastId.isBlank()) selectedBeastId = b.id
                if (isNew) "Kamu menjinakkan ${b.emoji} ${b.name}! Monster bisa dipanggil di pertarungan." else "${b.name} sudah jinak."
            }
        }
    }

    private fun rewardHint(level: LevelData): String {
        return when (level.rewardType) {
            RewardType.WEAPON -> "Hadiah kemenangan: senjata ${level.rewardWeapon?.name}."
            RewardType.JUTSU -> "Hadiah kemenangan: jurus ${level.rewardJutsu?.name}."
            RewardType.BEAST -> "Hadiah kemenangan: jinakkan ${level.rewardBeast?.name}."
        }
    }

    private fun resetForBattle() {
        player = createPlayer()
        enemy = createEnemyForLevel(currentLevel)
    }

    private fun createPlayer(): FighterState {
        return FighterState(
            name = "Kamu",
            maxHp = 120,
            hp = 120,
            maxChakra = 100,
            chakra = 60,
            weapon = GameData.weaponById(selectedWeaponId),
            jutsu = GameData.jutsuById(selectedJutsuId)
        )
    }

    private fun createEnemyForLevel(level: Int): EnemyState {
        val data = GameData.levelByNumber(level)
        return EnemyState(
            name = data.enemyName,
            maxHp = data.enemyMaxHp,
            hp = data.enemyMaxHp,
            weapon = data.enemyWeapon,
            jutsu = data.enemyJutsu,
            isBeast = data.isBossBeast
        )
    }

    private fun rollDamage(base: Int, critChance: Int): Int {
        val variance = Random.nextInt(-2, 4) // -2..3
        val crit = if (Random.nextInt(100) < critChance) (base / 4).coerceAtLeast(3) else 0
        return (base + variance + crit).coerceAtLeast(4)
    }

    private fun gainChakra(amount: Int) {
        player.chakra = (player.chakra + amount).coerceAtMost(player.maxChakra)
    }

    private fun normalizeSelections() {
        if (!ownedWeaponIds.contains(selectedWeaponId)) selectedWeaponId = GameData.FISTS.id
        if (selectedJutsuId != GameData.NO_JUTSU.id && !ownedJutsuIds.contains(selectedJutsuId)) selectedJutsuId = GameData.NO_JUTSU.id
        if (selectedBeastId.isNotBlank() && !ownedBeastIds.contains(selectedBeastId)) selectedBeastId = ""
    }

    private fun addLog(msg: String) {
        log.add(0, msg)
        if (log.size > 40) log.removeAt(log.lastIndex)
    }

    private fun saveMeta() {
        prefs.edit()
            .putInt(KEY_LEVEL, currentLevel)
            .putStringSet(KEY_OWNED_WEAPONS, ownedWeaponIds)
            .putStringSet(KEY_OWNED_JUTSUS, ownedJutsuIds)
            .putStringSet(KEY_OWNED_BEASTS, ownedBeastIds)
            .putString(KEY_SELECTED_WEAPON, selectedWeaponId)
            .putString(KEY_SELECTED_JUTSU, selectedJutsuId)
            .putString(KEY_SELECTED_BEAST, selectedBeastId)
            .putInt(KEY_WINS, battlesWon)
            .putInt(KEY_LOSSES, battlesLost)
            .apply()
    }

    companion object {
        private const val KEY_LEVEL = "level"
        private const val KEY_OWNED_WEAPONS = "owned_weapons"
        private const val KEY_OWNED_JUTSUS = "owned_jutsus"
        private const val KEY_OWNED_BEASTS = "owned_beasts"
        private const val KEY_SELECTED_WEAPON = "selected_weapon"
        private const val KEY_SELECTED_JUTSU = "selected_jutsu"
        private const val KEY_SELECTED_BEAST = "selected_beast"
        private const val KEY_WINS = "wins"
        private const val KEY_LOSSES = "losses"
    }
}

data class FighterState(
    val name: String,
    var maxHp: Int,
    var hp: Int,
    var maxChakra: Int,
    var chakra: Int,
    var weapon: Weapon,
    var jutsu: Jutsu,
    var summonUsed: Boolean = false
) {
    val isAlive: Boolean get() = hp > 0
    fun takeDamage(amount: Int) { hp = (hp - amount).coerceAtLeast(0) }
    fun heal(amount: Int) { hp = (hp + amount).coerceAtMost(maxHp) }
}

data class EnemyState(
    val name: String,
    var maxHp: Int,
    var hp: Int,
    var weapon: Weapon,
    var jutsu: Jutsu?,
    val isBeast: Boolean = false
) {
    val isAlive: Boolean get() = hp > 0
    fun takeDamage(amount: Int) { hp = (hp - amount).coerceAtLeast(0) }
}

data class TurnResult(
    val ok: Boolean,
    val message: String,
    val battleEnded: Boolean = false,
    val playerWon: Boolean = false,
    val rewardText: String? = null
)
