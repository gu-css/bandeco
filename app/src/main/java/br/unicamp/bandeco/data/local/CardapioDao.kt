package br.unicamp.bandeco.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface CardapioDao {

    @Query("SELECT * FROM refeicao ORDER BY data, tipo")
    suspend fun listarRefeicoes(): List<RefeicaoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvarRefeicoes(itens: List<RefeicaoEntity>)

    @Query("DELETE FROM refeicao")
    suspend fun limparTudo()

    /** Substitui o cache pelo payload inteiro da janela rolante de forma atômica. */
    @Transaction
    suspend fun salvarCardapio(itens: List<RefeicaoEntity>) {
        limparTudo()
        salvarRefeicoes(itens)
    }

    @Query("SELECT * FROM info_cardapio WHERE id = 1")
    suspend fun info(): InfoCardapioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvarInfo(info: InfoCardapioEntity)
}
