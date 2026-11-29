package br.unicamp.bandeco.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "refeicao", primaryKeys = ["data", "tipo"])
data class RefeicaoEntity(
    val data: String,
    val tipo: String,
    val pratoPrincipal: String,
    val acompanhamento: String,
    val guarnicao: String,
    val salada: String,
    val sobremesa: String,
    val bebida: String,
    val obs: String,
    val atualizadoEm: Long,
)

@Entity(tableName = "info_cardapio")
data class InfoCardapioEntity(
    @PrimaryKey val id: Int = 1,
    val informacao: String,
    val atualizadoEm: Long,
)
