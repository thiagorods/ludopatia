package com.ludopatia.game.infrastructure.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Cadastra as ligações (pré-requisitos) entre as estratégias de cada árvore.
 *
 * A tabela estrategia_conexao existia, mas nenhum seeder a preenchia; sem isso a tela de estratégias não
 * tem ligações para desenhar. A forma abaixo segue a imagem de referência da árvore de Publicidade
 * (ids 1 a 10) e foi repetida, como ponto de partida, para Plataforma (11 a 20) e Resistência (21 a 30).
 * Para uma árvore diferente, troque a matriz da respectiva árvore.
 */
public final class EstrategiaConexaoSeeder {

    // {origem, destino}, em posições de 1 a 10 dentro da árvore.
    private static final int[][] FORMA_PADRAO = {
            {1, 2}, {1, 3},     // raiz libera dois ramos
            {2, 4}, {3, 5},
            {4, 6}, {5, 7},
            {6, 8}, {7, 8},     // os ramos se encontram
            {8, 9}, {9, 10}
    };

    private static final int[] PRIMEIRO_ID_DE_CADA_ARVORE = {1, 11, 21};

    private EstrategiaConexaoSeeder() {
    }

    public static void popular(Connection connection) throws SQLException {
        String sql = """
                INSERT OR IGNORE INTO estrategia_conexao (
                    id_estrategia_origem, id_estrategia_destino
                )
                VALUES (?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int primeiro : PRIMEIRO_ID_DE_CADA_ARVORE) {
                for (int[] ligacao : FORMA_PADRAO) {
                    statement.setLong(1, primeiro + ligacao[0] - 1);
                    statement.setLong(2, primeiro + ligacao[1] - 1);
                    statement.addBatch();
                }
            }
            statement.executeBatch();
        }
    }
}
