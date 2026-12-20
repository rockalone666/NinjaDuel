package com.example.ninjaduel

import android.content.Context

class GameManager(context: Context) {
    private val prefs = context.getSharedPreferences("ninja_duel_prefs", Context.MODE_PRIVATE)

    var currentLevel: Int = prefs.getInt(KEY_LEVEL, 1).coerceIn(1, GameData.MAX_LEVEL)
        private set

    var wins: Int = prefs.getInt(KEY_WINS, 0)
        private set

    var losses: Int = prefs.getInt(KEY_LOSSES, 0)
        private set

    val weapons = prefs.getStringSet(KEY_WEAPONS, mutableSetOf(GameData.FISTS.id))?.toMutableSet()
        ?: mutableSetOf(GameData.FISTS.id)
    val jutsus = prefs.getStringSet(KEY_JUTSUS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
    val beasts = prefs.getStringSet(KEY_BEASTS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()

    var weaponId: String = prefs.getString(KEY_WEAPON, GameData.FISTS.id) ?: GameData.FISTS.id
        private set
    var jutsuId: String = prefs.getString(KEY_JUTSU, GameData.NO_JUTSU.id) ?: GameData.NO_JUTSU.id
        private set
    var beastId: String = prefs.getString(KEY_BEAST, "") ?: ""
        private set

    init {
        normalize()
    }

    fun levelData(): LevelData = GameData.level(currentLevel)
    fun weapon(): Weapon = GameData.weapon(weaponId)
    fun jutsu(): Jutsu = GameData.jutsu(jutsuId)
    fun beast(): Beast? = if (beastId.isBlank()) null else GameData.beast(beastId)

    /** Jumlah level yang sudah dikalahkan (currentLevel = level yang sedang dihadapi). */
    private val clearedLevels: Int get() = (currentLevel - 1).coerceIn(0, GameData.MAX_LEVEL)

    /**
     * Koleksi yang benar-benar bisa dipakai. Diambil dari data tersimpan DAN dari
     * progres level, supaya hadiah kemenangan tetap muncul walaupun set prefs
     * belum/kosong terbaca. Level 1-10 = senjata, 11-20 = jurus, 21-29 = monster.
     */
    fun ownedWeaponIds(): Set<String> {
        val ids = weapons.toMutableSet()
        for (i in 0 until minOf(GameData.WEAPONS.size, clearedLevels)) ids.add(GameData.WEAPONS[i].id)
        return ids
    }

    fun ownedJutsuIds(): Set<String> {
        val ids = jutsus.toMutableSet()
        val cleared = (clearedLevels - 10).coerceAtLeast(0)
        for (i in 0 until minOf(GameData.JUTSUS.size, cleared)) ids.add(GameData.JUTSUS[i].id)
        return ids
    }

    fun ownedBeastIds(): Set<String> {
        val ids = beasts.toMutableSet()
        val cleared = (clearedLevels - 20).coerceAtLeast(0)
        for (i in 0 until minOf(GameData.BEASTS.size, cleared)) ids.add(GameData.BEASTS[i].id)
        return ids
    }

    fun selectWeapon(id: String) {
        if (id == GameData.FISTS.id || ownedWeaponIds().contains(id)) { weaponId = id; save() }
    }

    fun selectJutsu(id: String) {
        if (id == GameData.NO_JUTSU.id || ownedJutsuIds().contains(id)) { jutsuId = id; save() }
    }

    fun selectBeast(id: String?) {
        val value = id ?: ""
        if (value.isBlank() || ownedBeastIds().contains(value)) { beastId = value; save() }
    }

    /** Dipanggil GameView saat musuh kalah. Returns teks hadiah. */
    fun onWin(): String {
        wins++
        val data = levelData()
        val text = when (data.rewardType) {
            RewardType.WEAPON -> {
                val w = data.rewardWeapon!!
                val isNew = weapons.add(w.id)
                if (isNew) "Senjata baru: ${w.emoji} ${w.name}" else "${w.name} sudah ada di koleksi"
            }
            RewardType.JUTSU -> {
                val j = data.rewardJutsu!!
                val isNew = jutsus.add(j.id)
                if (isNew) "Jurus baru: ${j.emoji} ${j.name}" else "${j.name} sudah kamu kuasai"
            }
            RewardType.BEAST -> {
                val b = data.rewardBeast!!
                val isNew = beasts.add(b.id)
                if (beastId.isBlank()) beastId = b.id
                if (isNew) "Monster jinak: ${b.emoji} ${b.name} (bisa dipanggil)" else "${b.name} sudah jinak"
            }
        }
        save()
        return text
    }

    fun onLose() {
        losses++
        save()
    }

    fun nextLevel() {
        currentLevel = if (currentLevel < GameData.MAX_LEVEL) currentLevel + 1 else 1
        save()
    }

    fun retry() { save() }

    fun reset() {
        currentLevel = 1
        wins = 0
        losses = 0
        weapons.clear(); weapons.add(GameData.FISTS.id)
        jutsus.clear(); beasts.clear()
        weaponId = GameData.FISTS.id
        jutsuId = GameData.NO_JUTSU.id
        beastId = ""
        save()
    }

    private fun normalize() {
        if (!ownedWeaponIds().contains(weaponId)) weaponId = GameData.FISTS.id
        if (jutsuId != GameData.NO_JUTSU.id && !ownedJutsuIds().contains(jutsuId)) jutsuId = GameData.NO_JUTSU.id
        if (beastId.isNotBlank() && !ownedBeastIds().contains(beastId)) beastId = ""
    }

    private fun save() {
        prefs.edit()
            .putInt(KEY_LEVEL, currentLevel)
            .putInt(KEY_WINS, wins)
            .putInt(KEY_LOSSES, losses)
            .putStringSet(KEY_WEAPONS, weapons.toSet())
            .putStringSet(KEY_JUTSUS, jutsus.toSet())
            .putStringSet(KEY_BEASTS, beasts.toSet())
            .putString(KEY_WEAPON, weaponId)
            .putString(KEY_JUTSU, jutsuId)
            .putString(KEY_BEAST, beastId)
            .apply()
    }

    companion object {
        private const val KEY_LEVEL = "level"
        private const val KEY_WINS = "wins"
        private const val KEY_LOSSES = "losses"
        private const val KEY_WEAPONS = "owned_weapons"
        private const val KEY_JUTSUS = "owned_jutsus"
        private const val KEY_BEASTS = "owned_beasts"
        private const val KEY_WEAPON = "selected_weapon"
        private const val KEY_JUTSU = "selected_jutsu"
        private const val KEY_BEAST = "selected_beast"
    }
}
