package com.reelslimit.app

/** Tüm kullanıcıya gösterilen mesajlar burada. Listelere satır ekleyip çıkarabilirsin. */
object Messages {
    const val LIMIT_REACHED_INSTAGRAM = "Bugünlük süren doldu. Instagram yarına kadar kapalı 🔒"
    const val LIMIT_REACHED_SHORTS = "Bugünlük süren doldu. Shorts yarına kadar kapalı, normal videolar açık."
    const val DECREASE_SNACKBAR = "Daha az kaydırma, daha çok hayat. Güzel seçim!"

    /** Limit ARTIRILIRKEN onay diyaloğunda rastgele gösterilir. */
    val INCREASE_CONFIRM = listOf(
        "Hayatından daha fazla dakikayı kaydırarak geçirmek istediğine emin misin?",
        "Harika fikir! O dakikalar zaten başka hiçbir işe yaramazdı.",
        "Algoritma sana teşekkür ediyor 🙂 Sen kendine edecek misin?",
        "Bir video daha, bir video daha... Bunu daha önce de duymuştuk.",
    )

    /** 5–10 dk */
    val SELECT_POSITIVE = listOf(
        "Süper! Kendine büyük bir iyilik yaptın 💪",
        "Bu kararla bugün saatlerin sana kalacak.",
    )

    /** 15–30 dk */
    val SELECT_NEUTRAL = listOf(
        "Makul bir denge. Bakalım sözünü tutacak mısın 😉",
    )

    /** 45–60 dk */
    val SELECT_IRONIC = listOf(
        "Bir saat mi? Bari film izle, en azından sonu var.",
        "Bu limit değil, mesai.",
    )

    /** 60 dk üstü (manuel giriş) */
    val SELECT_EXTREME = listOf(
        "Bu süreyle bir dil öğrenirdin. Ama tabii, kediler daha önemli.",
        "Bu artık hobi değil, yarı zamanlı iş. Maaş da yok üstelik.",
    )

    fun randomIncreaseConfirm(): String = INCREASE_CONFIRM.random()

    fun selectionFor(minutes: Int): String = when {
        minutes <= 10 -> SELECT_POSITIVE
        minutes <= 30 -> SELECT_NEUTRAL
        minutes <= 60 -> SELECT_IRONIC
        else -> SELECT_EXTREME
    }.random()
}
