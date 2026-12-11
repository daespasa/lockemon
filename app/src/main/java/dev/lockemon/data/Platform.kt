package dev.lockemon.data

enum class Platform(val backupSizes: IntRange) {
    GBA(131_072..262_144),
    NDS(524_288..1_048_576);

    companion object {
        private val ndsCode = Regex("(ADA|APA|CPU|IPK|IPG|IRB|IRA|IRE|IRD)[DEFIJKOPS]")

        fun forGame(game: String): Platform =
            if (game == "boundless-b2" || ndsCode.matches(game)) NDS else GBA
    }
}
