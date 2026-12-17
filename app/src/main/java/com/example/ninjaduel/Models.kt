package com.example.ninjaduel

enum class RewardType { WEAPON, JUTSU, BEAST }

data class Weapon(
    val id: String,
    val name: String,
    val damage: Int,
    val emoji: String,
    val description: String
)

data class Jutsu(
    val id: String,
    val name: String,
    val damage: Int,
    val chakraCost: Int,
    val emoji: String,
    val description: String
)

data class Beast(
    val id: String,
    val name: String,
    val tails: Int,
    val damage: Int,
    val emoji: String,
    val description: String
)

data class LevelData(
    val level: Int, // 1-based
    val enemyName: String,
    val enemyMaxHp: Int,
    val enemyWeapon: Weapon,
    val enemyJutsu: Jutsu? = null,
    val rewardType: RewardType,
    val rewardWeapon: Weapon? = null,
    val rewardJutsu: Jutsu? = null,
    val rewardBeast: Beast? = null,
    val isBossBeast: Boolean = false
)

object GameData {
    val FISTS = Weapon(
        id = "fists",
        name = "Tangan Kosong",
        damage = 6,
        emoji = "✊",
        description = "Serangan dasar tanpa senjata."
    )

    val NO_JUTSU = Jutsu(
        id = "no_jutsu",
        name = "Tanpa Jurus",
        damage = 0,
        chakraCost = 0,
        emoji = "🚫",
        description = "Belum memakai jurus."
    )

    // Level 1-10 rewards: ninja tools
    val WEAPONS: List<Weapon> = listOf(
        Weapon("kunai", "Kunai", 9, "🗡️", "Pisau lempar ninja, cepat dan tajam."),
        Weapon("shuriken", "Shuriken", 11, "✴️", "Bintang ninja untuk serangan jarak menengah."),
        Weapon("senbon", "Senbon", 12, "📍", "Jarum ninja, serangan presisi."),
        Weapon("tantou", "Tantō", 14, "🔪", "Belati pendek yang mematikan."),
        Weapon("makibishi", "Makibishi", 15, "⚙️", "Perangkap duri untuk melukai musuh."),
        Weapon("nunchaku", "Nunchaku", 17, "🥢", "Pukulan beruntun yang sulit ditahan."),
        Weapon("tekko_kagi", "Tekko-Kagi", 19, "🪝", "Cakar tangan untuk serangan agresif."),
        Weapon("kusarigama", "Kusarigama", 21, "⛓️", "Sabit rantai dengan jangkauan berbahaya."),
        Weapon("kyoketsu", "Kyoketsu Shoge", 23, "🪢", "Pisau tali yang lincah dan mengejutkan."),
        Weapon("katana", "Katana", 26, "⚔️", "Pedang legendaris ninja. Sangat mematikan.")
    )

    // Level 11-20 rewards: ninja jutsu
    val JUTSUS: List<Jutsu> = listOf(
        Jutsu("bunshin", "Jurus Bunshin", 18, 12, "👥", "Membuat bayangan untuk mengecoh lalu menyerang."),
        Jutsu("kawarimi", "Jurus Kawarimi", 20, 14, "💨", "Tipuan cepat diikuti serangan balasan."),
        Jutsu("katon", "Katon: Gōkakyū", 24, 18, "🔥", "Semburan bola api besar."),
        Jutsu("suiton", "Suiton: Suiryūdan", 26, 20, "🌊", "Serangan naga air yang menghantam."),
        Jutsu("futon", "Fūton: Shinkūha", 28, 22, "🌪️", "Gelombang angin tajam."),
        Jutsu("raiton", "Raiton: Raikiri", 32, 24, "⚡", "Tusukan petir berkecepatan tinggi."),
        Jutsu("doton", "Doton: Doryūheki", 30, 20, "🪨", "Benteng tanah yang dilanjutkan hantaman."),
        Jutsu("kagebunshin", "Kage Bunshin", 34, 26, "👤", "Klon bayangan nyata menyerang bersama."),
        Jutsu("chidori", "Chidori", 38, 30, "💥", "Serangan listrik pekat di tangan."),
        Jutsu("rasengan", "Rasengan", 42, 34, "🌀", "Bola chakra berputar dengan daya hancur besar.")
    )

    // Level 21-29 rewards: tamed tailed beasts (1-9 tails)
    val BEASTS: List<Beast> = listOf(
        Beast("shukaku", "Shukaku (Ekor 1)", 1, 28, "🦝", "Monster pasir berekor satu."),
        Beast("matatabi", "Matatabi (Ekor 2)", 2, 32, "🐱", "Monster api biru berekor dua."),
        Beast("isobu", "Isobu (Ekor 3)", 3, 36, "🦎", "Monster air berekor tiga."),
        Beast("son_goku", "Son Gokū (Ekor 4)", 4, 40, "🐵", "Monster lava berekor empat."),
        Beast("kokuo", "Kokuō (Ekor 5)", 5, 44, "🐎", "Monster uap berekor lima."),
        Beast("saiken", "Saiken (Ekor 6)", 6, 48, "🦥", "Monster asam berekor enam."),
        Beast("chomei", "Chōmei (Ekor 7)", 7, 52, "🪲", "Monster serangga berekor tujuh."),
        Beast("gyuki", "Gyūki (Ekor 8)", 8, 58, "🐂", "Monster banteng gurita berekor delapan."),
        Beast("kurama", "Kurama (Ekor 9)", 9, 66, "🦊", "Monster rubah berekor sembilan, paling kuat.")
    )

    val LEVELS: List<LevelData> = buildLevels()

    private fun buildLevels(): List<LevelData> {
        val list = mutableListOf<LevelData>()

        // 1-10: ninja enemies with weapons
        for (i in 0 until 10) {
            val w = WEAPONS[i]
            list.add(
                LevelData(
                    level = i + 1,
                    enemyName = "Ninja Pencuri ${i + 1}",
                    enemyMaxHp = 70 + (i * 10),
                    enemyWeapon = w,
                    enemyJutsu = null,
                    rewardType = RewardType.WEAPON,
                    rewardWeapon = w
                )
            )
        }

        // 11-20: ninja masters with jutsu
        for (i in 0 until 10) {
            val j = JUTSUS[i]
            // musuh jurus membawa senjata yang kuat juga agar terasa naik level
            val weapon = WEAPONS[(i + 5).coerceAtMost(WEAPONS.lastIndex)]
            list.add(
                LevelData(
                    level = 11 + i,
                    enemyName = "Ninja Master ${i + 1}",
                    enemyMaxHp = 170 + (i * 14),
                    enemyWeapon = weapon,
                    enemyJutsu = j,
                    rewardType = RewardType.JUTSU,
                    rewardJutsu = j
                )
            )
        }

        // 21-29: tailed beasts
        for (i in 0 until 9) {
            val b = BEASTS[i]
            list.add(
                LevelData(
                    level = 21 + i,
                    enemyName = b.name,
                    enemyMaxHp = 320 + (i * 35),
                    enemyWeapon = Weapon("beast_claw", "Cakar Monster", 20 + (i * 2), "🐾", "Serangan cakar monster."),
                    enemyJutsu = Jutsu("beast_bomb", "Bola Chakra Monster", 28 + (i * 4), 0, "🔮", "Serangan energi monster berekor."),
                    rewardType = RewardType.BEAST,
                    rewardBeast = b,
                    isBossBeast = true
                )
            )
        }

        return list
    }

    fun levelByNumber(level: Int): LevelData {
        val idx = (level - 1).coerceIn(0, LEVELS.lastIndex)
        return LEVELS[idx]
    }

    fun weaponById(id: String): Weapon = if (id == FISTS.id) FISTS else WEAPONS.find { it.id == id } ?: FISTS
    fun jutsuById(id: String): Jutsu = if (id == NO_JUTSU.id) NO_JUTSU else JUTSUS.find { it.id == id } ?: NO_JUTSU
    fun beastById(id: String): Beast? = BEASTS.find { it.id == id }
}
