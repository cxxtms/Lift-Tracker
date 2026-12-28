package com.lifttracker.app.voice

import androidx.annotation.StringRes
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str

/**
 * Words of one side of lifting that voice input should expect, most used first. The user picks the
 * packs in Settings › Voice Input. The recognizer takes a limited number of them, so an important
 * word belongs near the top of its list.
 *
 * [heardAs] lists what recognizers write instead of a word ("front squad"). Only things nobody would
 * mean while talking about training belong there: they are always replaced.
 */
enum class VocabularyPack(
    @StringRes private val labelRes: Int,
    @StringRes private val examplesRes: Int,
    english: String,
    chinese: String,
    heardAs: String,
) {
    BASICS(
        R.string.voice_pack_basics, R.string.voice_pack_basics_examples,
        english = """
            reps, RPE, AMRAP, one rep max, superset, drop set, warm-up set, working set, deadlift, bench press, squat,
            barbell, dumbbell, kettlebell, Smith machine, EZ bar, trap bar, cable machine, squat rack, resistance band,
            lats, traps, glutes, hamstrings, quads, calves, delts, rear delts, biceps, triceps, forearms, pecs, obliques,
            back-off set, rest-pause, giant set, RIR, reps in reserve, personal record, progressive overload, deload week,
            time under tension, eccentric, concentric, isometric, range of motion, push pull legs, upper lower split,
            rhomboids, rotator cuff, hip flexors, adductors, erector spinae, lifting belt, lifting straps, wrist wraps,
            knee sleeves
        """,
        chinese = """
            卧推, 深蹲, 硬拉, 组间休息, 热身组, 正式组, 超级组, 递减组, 力竭, 最大重量, 杠铃, 哑铃, 壶铃, 史密斯机, 龙门架,
            曲杆, 六角杠, 深蹲架, 杠铃片, 弹力带, 背阔肌, 斜方肌, 臀大肌, 腘绳肌, 股四头肌, 三角肌, 肱二头肌, 肱三头肌, 胸大肌,
            后束, 中束, 前束, 渐进超负荷, 减载周, 离心, 向心, 顶峰收缩, 动作幅度, 训练容量, 最好成绩, 平台期, 推拉腿,
            上下肢分化, 巨人组, 臀中肌, 菱形肌, 竖脊肌, 髋屈肌, 内收肌, 肩袖, 腹直肌, 腹斜肌, 护腕, 助力带, 护膝, 每组, 做组
        """,
        heardAs = """
            am rap = AMRAP, dumb bell = dumbbell, bar bell = barbell, kettle bell = kettlebell, dead lifts = deadlifts,
            squad rack = squat rack, reps and reserve = reps in reserve,
            smith's machine = Smith machine, easy bar curl = EZ bar curl, rear dealt = rear delt, rear dealts = rear delts,
            最大众量 = 最大重量, 国绳肌 = 腘绳肌, 帼绳肌 = 腘绳肌
        """,
    ),
    BODYBUILDING(
        R.string.voice_pack_bodybuilding, R.string.voice_pack_bodybuilding_examples,
        english = """
            incline bench press, lat pulldown, lateral raise, Romanian deadlift, leg press, hip thrust, pec deck, chest fly,
            cable crossover, seated cable row, bent-over row, T-bar row, dumbbell row, face pull, overhead press,
            Arnold press, rear delt fly, front raise, upright row, shrugs, hammer curl, preacher curl, concentration curl,
            spider curl, biceps curl, skull crusher, triceps pushdown, close-grip bench press, dips, pull-ups, chin-ups,
            push-ups, hack squat, leg extension, leg curl, Bulgarian split squat, walking lunge, goblet squat, calf raise,
            hanging leg raise, cable crunch, ab wheel, dumbbell pullover, good morning, bodybuilder, bodybuilding, hypertrophy,
            muscle pump, bulking, cutting, lean bulk, body recomposition, posing routine, peak week, classic physique,
            muscle group, body fat, mind-muscle connection
        """,
        chinese = """
            上斜卧推, 哑铃卧推, 高位下拉, 侧平举, 罗马尼亚硬拉, 腿举, 臀推, 蝴蝶机夹胸, 绳索夹胸, 哑铃飞鸟, 坐姿划船, 俯身划船,
            单臂划船, 引体向上, 双杠臂屈伸, 俯卧撑, 直臂下压, 面拉, 耸肩, 坐姿推举, 肩推, 阿诺德推举, 前平举, 反向飞鸟, 直立划船,
            二头弯举, 锤式弯举, 牧师凳弯举, 集中弯举, 仰卧臂屈伸, 绳索下压, 窄距卧推, 哈克深蹲, 腿屈伸, 腿弯举, 直腿硬拉,
            保加利亚分腿蹲, 箭步蹲, 高脚杯深蹲, 臀桥, 提踵, 山羊挺身, 卷腹, 悬垂举腿, 健腹轮, 平板支撑, 下斜卧推, 健美,
            健美运动员, 增肌, 减脂, 备赛, 泵感, 围度, 肌肥大, 分化训练, 体脂率, 古典健美, 念动一致
        """,
        heardAs = """
            peck deck = pec deck, pack deck = pec deck, let pull down = lat pulldown, lap pull down = lat pulldown,
            lat pull downs = lat pulldowns, calf raze = calf raise, calf rays = calf raise, lateral rays = lateral raise,
            lateral raze = lateral raise, leg raze = leg raise, hack squad = hack squat, goblet squad = goblet squat,
            split squad = split squat, split squads = split squats, bulgarian split squad = Bulgarian split squat,
            skull crushes = skull crushers, face pool = face pull, face pools = face pulls, flute bridge = glute bridge,
            creature curl = preacher curl, teacher curl = preacher curl, hip trust = hip thrust, hip trusts = hip thrusts,
            hyper trophy = hypertrophy, tricep push down = triceps pushdown, roman deadlift = Romanian deadlift,
            body builder = bodybuilder, body building = bodybuilding,
            哈克身蹲 = 哈克深蹲, 保加利亚分腿敦 = 保加利亚分腿蹲, 剪步蹲 = 箭步蹲, 建步蹲 = 箭步蹲, 高位下啦 = 高位下拉
        """,
    ),
    POWERLIFTING(
        R.string.voice_pack_powerlifting, R.string.voice_pack_powerlifting_examples,
        english = """
            sumo deadlift, conventional deadlift, low-bar squat, high-bar squat, pause squat, paused bench press, top set,
            powerlifting, powerlifter, deficit deadlift, rack pull, block pull, box squat, front squat, floor press,
            board press, Larsen press, Spoto press, safety bar squat, tempo squat, hook grip, mixed grip, leg drive,
            sticking point, opener, second attempt, third attempt, meet prep, peaking block, max effort, dynamic effort,
            heavy single, five by five, competition bench, Wilks score, accessory work
        """,
        chinese = """
            力量举, 三大项, 相扑硬拉, 传统硬拉, 低杠深蹲, 高杠深蹲, 暂停深蹲, 停顿卧推, 顶组, 箱式深蹲, 前蹲, 颈前深蹲,
            赤字硬拉, 垫高硬拉, 架上硬拉, 地板卧推, 木板卧推, 节奏深蹲, 锁握, 正反握, 起桥, 腿部驱动, 粘滞点, 开把重量,
            第二把, 第三把, 总成绩, 极限单次, 辅助动作, 五乘五, 腰带
        """,
        heardAs = """
            sumo dead lift = sumo deadlift, front squad = front squat, box squad = box squat, back squad = back squat,
            pause squad = pause squat, low bar squad = low-bar squat, high bar squad = high-bar squat,
            power lifting = powerlifting, power lifter = powerlifter, larson press = Larsen press,
            相扑应拉 = 相扑硬拉, 低杠身蹲 = 低杠深蹲, 高杠身蹲 = 高杠深蹲
        """,
    ),
    WEIGHTLIFTING(
        R.string.voice_pack_weightlifting, R.string.voice_pack_weightlifting_examples,
        english = """
            snatch, clean and jerk, power clean, power snatch, hang clean, hang snatch, hang power clean, hang power snatch,
            overhead squat, snatch balance, snatch pull, clean pull, push press, push jerk, split jerk, power jerk,
            squat clean, squat snatch, snatch-grip deadlift, muscle snatch, tall snatch, drop snatch, block snatch,
            block clean, clean high pull, weightlifting, weightlifter, front rack, first pull, second pull,
            triple extension, weightlifting shoes, Sinclair
        """,
        chinese = """
            抓举, 挺举, 高翻, 高抓, 悬垂高翻, 悬垂抓举, 下蹲翻, 下蹲抓, 过顶深蹲, 抓举支撑蹲, 宽拉, 窄拉, 借力推举, 借力挺,
            箭步挺, 下蹲挺, 上挺, 举重, 举重运动员, 提铃, 引膝, 三关节伸展, 前架位, 直腿抓, 抓举硬拉, 举重鞋, 试举
        """,
        heardAs = """
            clean and jerks = clean and jerk, cleaning jerk = clean and jerk, clean in jerk = clean and jerk,
            clean and jurk = clean and jerk, overhead squad = overhead squat,
            squad clean = squat clean, squad snatch = squat snatch, snatch grip dead lift = snatch-grip deadlift,
            weight lifting = weightlifting, weight lifter = weightlifter
        """,
    ),
    CONDITIONING(
        R.string.voice_pack_conditioning, R.string.voice_pack_conditioning_examples,
        english = """
            kettlebell swing, burpees, box jumps, farmer's walk, plank, thruster, wall balls, Turkish get-up, sled push,
            sled pull, battle ropes, rowing machine, assault bike, ski erg, double-unders, muscle-up, toes to bar,
            handstand push-up, mountain climbers, jumping jacks, EMOM, HIIT session, Tabata, WOD, CrossFit, Hyrox, zone two,
            interval training, treadmill, elliptical, stair climber, heart rate
        """,
        chinese = """
            壶铃摇摆, 波比跳, 跳箱, 农夫行走, 火箭推, 药球, 土耳其起立, 推雪橇, 战绳, 划船机, 风阻单车, 滑雪机, 双摇跳绳, 双力臂,
            倒立撑, 登山跑, 开合跳, 高强度间歇, 循环训练, 有氧, 跑步机, 椭圆机, 爬楼机, 心率区间, 功能性训练
        """,
        heardAs = """
            e mom = EMOM, farmers walk = farmer's walk, farmer walk = farmer's walk, turkish getup = Turkish get-up,
            kettle bell swing = kettlebell swing, sled pool = sled pull, cross fit = CrossFit, high rocks = Hyrox,
            博比跳 = 波比跳, 波比条 = 波比跳
        """,
    );

    val label: String get() = str(labelRes)
    /** A few of its words, for the Settings page. */
    val examples: String get() = str(examplesRes)

    val english: List<String> = split(english)
    val chinese: List<String> = split(chinese)
    val heardAs: Map<String, String> = split(heardAs).associate { line ->
        val (heard, term) = line.split(" = ", limit = 2)
        heard.trim() to term.trim()
    }

    /** Its words, English and Chinese in turn. */
    val terms: List<String> get() = interleave(listOf(english, chinese))

    companion object {
        /** The words of [packs]: the first of each, then the second of each, and so on. */
        fun termsOf(packs: Collection<VocabularyPack>): List<String> = interleave(packs.map { it.terms }).distinct()

        fun heardAsOf(packs: Collection<VocabularyPack>): Map<String, String> =
            packs.fold(LinkedHashMap()) { all, pack -> all.apply { putAll(pack.heardAs) } }
    }
}

private fun split(words: String) = words.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

/** The first of each list, then the second of each, and so on. */
private fun interleave(lists: List<List<String>>): List<String> {
    val longest = lists.maxOfOrNull { it.size } ?: 0
    return (0 until longest).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
}
