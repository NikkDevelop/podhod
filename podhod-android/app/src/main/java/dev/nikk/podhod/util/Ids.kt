package dev.nikk.podhod.util

import java.util.UUID

/** Короткий идентификатор для записей и связи между ними. */
fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
