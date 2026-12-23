package io.github.raghavsatyadev.androidworld.core.domain.text

/** Formats a count with singular/plural noun, e.g. `1 service` vs `3 services`. */
fun countLabel(count: Int, singular: String, plural: String = "${singular}s"): String =
    if (count == 1) "1 $singular" else "$count $plural"
