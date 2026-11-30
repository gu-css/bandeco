package br.unicamp.bandeco.core.util

import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Formato único de hora "HH:mm" da UI (pills, widget, câmeras). */
internal val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Fuso oficial dos restaurantes da UNICAMP (Campinas/BRT). */
internal val ZONA_UNICAMP: ZoneId = ZoneId.of("America/Sao_Paulo")
