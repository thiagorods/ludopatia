
package com.ludopatia.game.infrastructure.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class MigracaoMvp {

    private MigracaoMvp() {
    }

    public static void migrar() throws SQLException {

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            // A configuração deve mudar ANTES da transação.
            // A tabela partida possui tabelas dependentes.
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = OFF");
            }

            connection.setAutoCommit(false);

            try {
                // 1. Atualiza a estrutura de partida.
                if (tabelaExiste(connection, "partida")) {

                    boolean possuiCapital = colunaExiste(
                            connection, "partida", "valor_capital"
                    );

                    boolean possuiFalencia =
                            tabelaAceitaFalencia(connection);

                    if (possuiCapital || !possuiFalencia) {
                        recriarTabelaPartida(connection);
                    }
                }

                // 2. Renomeia a coluna da população.
                if (tabelaExiste(connection, "partida_pais")) {

                    boolean colunaAntiga = colunaExiste(
                            connection,
                            "partida_pais",
                            "num_populacao"
                    );

                    boolean colunaNova = colunaExiste(
                            connection,
                            "partida_pais",
                            "num_nao_expostos"
                    );

                    if (colunaAntiga && colunaNova) {
                        throw new SQLException(
                                "Foram encontradas as duas colunas "
                                        + "de população em partida_pais."
                        );
                    }

                    if (colunaAntiga) {
                        executar(connection, """
                                ALTER TABLE partida_pais
                                RENAME COLUMN num_populacao
                                TO num_nao_expostos
                                """);
                    }
                }

                // 3. Remove Capital do catálogo de estratégias.
                if (tabelaExiste(connection, "estrategia")
                        && colunaExiste(
                        connection,
                        "estrategia",
                        "custo_capital")) {

                    executar(connection, """
                            ALTER TABLE estrategia
                            DROP COLUMN custo_capital
                            """);
                }

                // 4. Confere a integridade referencial.
                try (Statement st = connection.createStatement();
                     ResultSet rs = st.executeQuery(
                             "PRAGMA foreign_key_check")) {

                    if (rs.next()) {
                        throw new SQLException(
                                "A migração identificou uma "
                                        + "violação de chave estrangeira. "
                                        + "Tabela: " + rs.getString(1)
                        );
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }

                throw e;

            } finally {

                // Reativa as chaves estrangeiras fora da transação.
                connection.setAutoCommit(true);

                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA foreign_keys = ON");
                }
            }
        }
    }

    private static void recriarTabelaPartida(
            Connection connection) throws SQLException {

        // Cria uma nova estrutura, mantendo os IDs antigos.
        executar(connection, """
                CREATE TABLE partida_migracao_mvp (
                    id_partida INTEGER PRIMARY KEY,

                    id_pais_inicial INTEGER NOT NULL,

                    nome_empresa TEXT NOT NULL
                        CHECK (LENGTH(TRIM(nome_empresa)) > 0),

                    status TEXT NOT NULL DEFAULT 'EM_ANDAMENTO'
                        CHECK (status IN (
                            'EM_ANDAMENTO',
                            'PAUSADO',
                            'VITORIA',
                            'DERROTA',
                            'EM_FALENCIA'
                        )),

                    ciclo INTEGER NOT NULL DEFAULT 0
                        CHECK (ciclo >= 0),

                    valor_influencia INTEGER NOT NULL DEFAULT 0
                        CHECK (valor_influencia >= 0),

                    FOREIGN KEY (id_pais_inicial)
                        REFERENCES pais(id)
                )
                """);

        // Copia os dados, descartando apenas valor_capital.
        executar(connection, """
                INSERT INTO partida_migracao_mvp (
                    id_partida,
                    id_pais_inicial,
                    nome_empresa,
                    status,
                    ciclo,
                    valor_influencia
                )
                SELECT
                    id_partida,
                    id_pais_inicial,
                    nome_empresa,
                    status,
                    ciclo,
                    valor_influencia
                FROM partida
                """);

        // Substitui a estrutura antiga pela nova.
        executar(connection, "DROP TABLE partida");

        executar(connection, """
                ALTER TABLE partida_migracao_mvp
                RENAME TO partida
                """);
    }

    private static boolean tabelaExiste(
            Connection connection,
            String tabela) throws SQLException {

        String sql = """
                SELECT 1
                FROM sqlite_master
                WHERE type = 'table'
                  AND name = ?
                """;

        try (PreparedStatement st =
                     connection.prepareStatement(sql)) {

            st.setString(1, tabela);

            try (ResultSet rs = st.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean colunaExiste(
            Connection connection,
            String tabela,
            String coluna) throws SQLException {

        // Os nomes de tabela são constantes internas do projeto.
        String sql = "PRAGMA table_info(" + tabela + ")";

        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {

                if (coluna.equalsIgnoreCase(
                        rs.getString("name"))) {

                    return true;
                }
            }
        }

        return false;
    }

    private static boolean tabelaAceitaFalencia(
            Connection connection) throws SQLException {

        String sql = """
                SELECT sql
                FROM sqlite_master
                WHERE type = 'table'
                  AND name = 'partida'
                """;

        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            return rs.next()
                    && rs.getString(1)
                    .contains("'EM_FALENCIA'");
        }
    }

    private static void executar(
            Connection connection,
            String sql) throws SQLException {

        try (Statement st = connection.createStatement()) {
            st.execute(sql);
        }
    }
}
