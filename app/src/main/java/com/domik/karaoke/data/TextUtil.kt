package com.domik.karaoke.data

import java.text.Normalizer

/** Bỏ dấu tiếng Việt để so khớp: "Nắng Ấm" -> "nang am". */
fun String.unaccent(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D')
        .lowercase()
