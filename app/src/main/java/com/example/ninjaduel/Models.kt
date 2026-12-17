package com.example.ninjaduel

enum class RewardType { WEAPON, JUTSU, BEAST }
enum class EnemyKind { NINJA, MASTER, BEAST }

data class Weapon(
    val id: String,
    val name: String,
    val damage: Int,
    val emoji: String,
    val description: String,
    val reach: Int = 100,
    val projectile: Boolean = false
)

data class Jutsu(
    val id: String,
    val name: String,
    val damage: Int,
    val chakraCost: Int,
    val emoji: String,
    val description: String,
    val projectile: Boolean = true,
    val speed: Float = 520f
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
    val level: Int,
    val enemyName: String,
    val enemyHp: Int,
    val enemyDamage: Int,
    val enemySpeed: Float,
    val enemyKind: EnemyKind,
    val enemyWeapon: Weapon,
    val enemyJutsu: Jutsu? = null,
    val rewardType: RewardType,
    val rewardWeapon: Weapon? = null,
    val rewardJutsu: Jutsu? = null,
    val rewardBeast: Beast? = null,
    val platformLayout: Int = level % 3
)

object GameData {
    const val MAX_LEVEL = 29
    const val WORLD_WIDTH = 1600f
    const val WORLD_HEIGHT = 900f
    const val GROUND_Y = 760f

    val FISTS = Weapon("fists", "Tangan Kosong", 8, "✊", "Pukulan cepat tanpa senjata.", reach = 92)

    val NO_JUTSU = Jutsu("no_jutsu", "Tanpa Jurus", 0, 0, "🚫", "Belum mempelajari jurus.", projectile = false)

    val WEAPONS: List<Weapon> = listOf(
        Weapon("kunai", "Kunai", 11, "🗡️", "Pisau lempar cepat.", reach = 120, projectile = true),
        Weapon("shuriken", "Shuriken", 12, "✴️", "Bintang lempar tajam.", reach = 130, projectile = true),
        Weapon("senbon", "Senbon", 13, "📍", "Jarum presisi.", reach = 115, projectile = true),
        Weapon("tantou", "Tantō", 15, "🔪", "Belati pendek.", reach = 118),
        Weapon("makibishi", "Makibishi", 16, "⚙️", "Duri runcing.", reach = 110),
        Weapon("nunchaku", "Nunchaku", 17, "🥢", "Pukulan beruntun.", reach = 145),
        Weapon("tekko_kagi", "Tekko-Kagi", 19, "🪝", "Cakar tangan.", reach = 130),
        Weapon("kusarigama", "Kusarigama", 21, "⛓️", "Sabit rantai jauh.", reach = 170),
        Weapon("kyoketsu", "Kyoketsu Shoge", 23, "🪢", "Pisau tali lincah.", reach = 165),
        Weapon("katana", "Katana", 26, "⚔️", "Pedang legendaris.", reach = 180)
    )

    val JUTSUS: List<Jutsu> = listOf(
        Jutsu("bunshin", "Bunshin Rush", 18, 12, "👥", "Klon menyerang cepat.", speed = 560f),
        Jutsu("kawarimi", "Kawarimi Slash", 20, 14, "💨", "Tipuan lalu serangan.", speed = 620f),
        Jutsu("katon", "Katon: Gōkakyū", 24, 18, "🔥", "Bola api besar.", speed = 480f),
        Jutsu("suiton", "Suiton: Suiryūdan", 26, 20, "🌊", "Naga air menghantam.", speed = 500f),
        Jutsu("futon", "Fūton: Shinkūha", 28, 22, "🌪️", "Gelombang angin tajam.", speed = 620f),
        Jutsu("raiton", "Raiton: Raikiri", 32, 24, "⚡", "Serangan petir.", speed = 700f),
        Jutsu("doton", "Doton: Doryūheki", 30, 20, "🪨", "Hantaman tanah.", speed = 430f),
        Jutsu("kagebunshin", "Kage Bunshin", 34, 26, "👤", "Klon bayangan menyerang.", speed = 580f),
        Jutsu("chidori", "Chidori", 38, 30, "💥", "Listrik pekat.", speed = 680f),
        Jutsu("rasengan", "Rasengan", 42, 34, "🌀", "Bola chakra berputar.", speed = 520f)
    )

    val BEASTS: List<Beast> = listOf(
        Beast("shukaku", "Shukaku", 1, 24, "🦝", "Monster pasir ekor 1."),
        Beast("matatabi", "Matatabi", 2, 28, "🐱", "Monster api ekor 2."),
        Beast("isobu", "Isobu", 3, 32, "🦎", "Monster air ekor 3."),
        Beast("son_goku", "Son Gokū", 4, 36, "🐵", "Monster lava ekor 4."),
        Beast("kokuo", "Kokuō", 5, 40, "🐎", "Monster uap ekor 5."),
        Beast("saiken", "Saiken", 6, 44, "🦥", "Monster asam ekor 6."),
        Beast("chomei", "Chōmei", 7, 48, "🪲", "Monster serangga ekor 7."),
        Beast("gyuki", "Gyūki", 8, 54, "🐂", "Monster banteng ekor 8."),
        Beast("kurama", "Kurama", 9, 62, "🦊", "Rubah ekor 9.")
    )

    val LEVELS: List<LevelData> = buildLevels()

    private fun buildLevels(): List<LevelData> {
        val list = mutableListOf<LevelData>()
        for (i in WEAPONS.indices) {
            val w = WEAPONS[i]
            list.add(
                LevelData(
                    level = i + 1,
                    enemyName = "Ninja Pencuri ${i + 1}",
                    enemyHp = 70 + i * 10,
                    enemyDamage = 8 + i,
                    enemySpeed = 180f + i * 5f,
                    enemyKind = EnemyKind.NINJA,
                    enemyWeapon = w,
                    rewardType = RewardType.WEAPON,
                    rewardWeapon = w
                )
            )
        }
        for (i in JUTSUS.indices) {
            val j = JUTSUS[i]
            val w = WEAPONS[(i + 5).coerceAtMost(WEAPONS.lastIndex)]
            list.add(
                LevelData(
                    level = 11 + i,
                    enemyName = "Ninja Master ${i + 1}",
                    enemyHp = 150 + i * 15,
                    enemyDamage = 13 + i,
                    enemySpeed = 200f + i * 6f,
                    enemyKind = EnemyKind.MASTER,
                    enemyWeapon = w,
                    enemyJutsu = j,
                    rewardType = RewardType.JUTSU,
                    rewardJutsu = j
                )
            )
        }
        for (i in BEASTS.indices) {
            val b = BEASTS[i]
            list.add(
                LevelData(
                    level = 21 + i,
                    enemyName = "${b.name} (${b.tails} Ekor)",
                    enemyHp = 260 + i * 35,
                    enemyDamage = 20 + i * 3,
                    enemySpeed = 160f + i * 8f,
                    enemyKind = EnemyKind.BEAST,
                    enemyWeapon = Weapon("claw", "Cakar Monster", 18 + i * 2, "🐾", "Cakar monster.", reach = 150),
                    enemyJutsu = Jutsu("beast_ball", "Bola Chakra", 26 + i * 4, 0, "🔮", "Serangan energi monster.", speed = 440f),
                    rewardType = RewardType.BEAST,
                    rewardBeast = b
                )
            )
        }
        return list
    }

    fun level(level: Int): LevelData = LEVELS[(level - 1).coerceIn(0, LEVELS.lastIndex)]
    fun weapon(id: String): Weapon = if (id == FISTS.id) FISTS else WEAPONS.find { it.id == id } ?: FISTS
    fun jutsu(id: String): Jutsu = if (id == NO_JUTSU.id) NO_JUTSU else JUTSUS.find { it.id == id } ?: NO_JUTSU
    fun beast(id: String): Beast? = BEASTS.find { it.id == id }
}
