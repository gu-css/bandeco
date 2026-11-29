package br.unicamp.bandeco.core.util

import java.time.format.DateTimeFormatter

/** Formato único de hora "HH:mm" da UI (pills, widget, câmeras). */
internal val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
