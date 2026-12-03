
package com.ludopatia.game.infrastructure.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void inicializar() throws SQLException {

        // Atualiza a estrutura antiga de partida, se necessário.
        // Esta migração possui sua própria transação porque
        // existem outras tabelas com FK para partida.
        migrarTabelaPartidaSeNecessario();

        String sqlPais = """
                CREATE TABLE IF NOT EXISTS pais (
                    id INTEGER PRIMARY KEY,
                    nome TEXT NOT NULL UNIQUE,
                    continente TEXT NOT NULL,

                    populacao_total INTEGER NOT NULL DEFAULT 0
                        CHECK (populacao_total >= 0),

                    acessibilidade INTEGER NOT NULL
                        CHECK (acessibilidade BETWEEN 0 AND 100),

                    receptividade INTEGER NOT NULL
                        CHECK (receptividade BETWEEN 0 AND 100),

                    vulnerabilidade INTEGER NOT NULL
                        CHECK (vulnerabilidade BETWEEN 0 AND 100),

                    resistencia INTEGER NOT NULL
                        CHECK (resistencia BETWEEN 0 AND 100),

                    bonus_expansao_percentual REAL NOT NULL
                        CHECK (bonus_expansao_percentual >= 0),

                    categoria TEXT NOT NULL
                        CHECK (categoria IN (
                            'ENTRADA_FACIL',
                            'CRESCIMENTO_PROMISSOR',
                            'EXPANSAO_LIMITADA',
                            'MERCADO_DESAFIADOR',
                            'MERCADO_BLOQUEADO'
                        )),

                    descricao TEXT NOT NULL DEFAULT ''
                )
                """;

        String sqlRecurso = """
                CREATE TABLE IF NOT EXISTS recurso (
                    id_recurso INTEGER PRIMARY KEY,

                    nome TEXT NOT NULL UNIQUE,
                    descricao TEXT NOT NULL,

                    valor_inicial INTEGER NOT NULL
                        CHECK (valor_inicial >= 0)
                )
                """;

        String sqlTipoEstrategia = """
                CREATE TABLE IF NOT EXISTS tipo_estrategia (
                    id_tipo INTEGER PRIMARY KEY,
                    nome TEXT NOT NULL UNIQUE,
                    descricao TEXT NOT NULL
                )
                """;

        String sqlEstrategia = """
                CREATE TABLE IF NOT EXISTS estrategia (
                    id_estrategia INTEGER PRIMARY KEY,
                    id_tipo INTEGER NOT NULL,

                    titulo TEXT NOT NULL,
                    descricao TEXT NOT NULL,
                    icone TEXT,

                    custo_influencia INTEGER
                        CHECK (custo_influencia >= 0),

                    valor_exposicao REAL
                        CHECK (valor_exposicao BETWEEN 0 AND 1),

                    valor_conversao REAL,
                    valor_retencao REAL,
                    valor_agravamento REAL,
                    valor_recuperacao REAL,
                    valor_conscientizacao REAL,
                    valor_expansao REAL,

                    FOREIGN KEY (id_tipo)
                        REFERENCES tipo_estrategia(id_tipo)
                )
                """;

        String sqlEstrategiaConexao = """
                CREATE TABLE IF NOT EXISTS estrategia_conexao (
                    id_estrategia_origem INTEGER NOT NULL,
                    id_estrategia_destino INTEGER NOT NULL,

                    PRIMARY KEY (
                        id_estrategia_origem,
                        id_estrategia_destino
                    ),

                    FOREIGN KEY (id_estrategia_origem)
                        REFERENCES estrategia(id_estrategia),

                    FOREIGN KEY (id_estrategia_destino)
                        REFERENCES estrategia(id_estrategia)
                )
                """;

        // CAPITAL REMOVIDO E EM_FALENCIA ADICIONADO.
        String sqlPartida = """
                CREATE TABLE IF NOT EXISTS partida (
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
                """;

        String sqlNoticia = """
                CREATE TABLE IF NOT EXISTS noticia (
                    id_noticia INTEGER PRIMARY KEY,

                    titulo TEXT NOT NULL
                        CHECK (LENGTH(TRIM(titulo)) > 0),

                    descricao TEXT NOT NULL
                        CHECK (LENGTH(TRIM(descricao)) > 0),

                    tipo TEXT NOT NULL
                        CHECK (LENGTH(TRIM(tipo)) > 0)
                )
                """;

        String sqlPartidaNoticias = """
                CREATE TABLE IF NOT EXISTS partida_noticias (
                    id_partida INTEGER NOT NULL,
                    id_noticia INTEGER NOT NULL,

                    ciclo_gerado INTEGER NOT NULL
                        CHECK (ciclo_gerado >= 0),

                    PRIMARY KEY (
                        id_partida,
                        id_noticia,
                        ciclo_gerado
                    ),

                    FOREIGN KEY (id_partida)
                        REFERENCES partida(id_partida),

                    FOREIGN KEY (id_noticia)
                        REFERENCES noticia(id_noticia)
                )
                """;

        String sqlPartidaEstrategia = """
                CREATE TABLE IF NOT EXISTS partida_estrategia (
                    id_partida INTEGER NOT NULL,
                    id_estrategia INTEGER NOT NULL,

                    PRIMARY KEY (
                        id_partida,
                        id_estrategia
                    ),

                    FOREIGN KEY (id_partida)
                        REFERENCES partida(id_partida),

                    FOREIGN KEY (id_estrategia)
                        REFERENCES estrategia(id_estrategia)
                )
                """;

        // COLUNA num_nao_expostos ATUALIZADA.
        String sqlPartidaPais = """
                CREATE TABLE IF NOT EXISTS partida_pais (
                    id_partida INTEGER NOT NULL,
                    id_pais INTEGER NOT NULL,

                    num_nao_expostos INTEGER NOT NULL DEFAULT 0
                        CHECK (num_nao_expostos >= 0),

                    num_expostos INTEGER NOT NULL DEFAULT 0
                        CHECK (num_expostos >= 0),

                    num_jogadores INTEGER NOT NULL DEFAULT 0
                        CHECK (num_jogadores >= 0),

                    num_jogadores_recorrentes INTEGER NOT NULL DEFAULT 0
                        CHECK (num_jogadores_recorrentes >= 0),

                    num_jogadores_em_risco INTEGER NOT NULL DEFAULT 0
                        CHECK (num_jogadores_em_risco >= 0),

                    num_recuperados INTEGER NOT NULL DEFAULT 0
                        CHECK (num_recuperados >= 0),
                    
                    num_jogadores_em_falencia INTEGER NOT NULL DEFAULT 0
                        CHECK (num_jogadores_em_falencia >= 0),

                    num_expostos_acumulado INTEGER NOT NULL DEFAULT 0
                        CHECK (num_expostos_acumulado >= 0),
                    ativo INTEGER NOT NULL DEFAULT 0
                        CHECK (ativo IN (0, 1)),

                    valor_reacao_pais REAL,

                    PRIMARY KEY (
                        id_partida,
                        id_pais
                    ),

                    FOREIGN KEY (id_partida)
                        REFERENCES partida(id_partida),

                    FOREIGN KEY (id_pais)
                        REFERENCES pais(id)
                )
                """;

        String sqlMarcoInfluencia = """
                CREATE TABLE IF NOT EXISTS marco_influencia (
                    id_marco INTEGER PRIMARY KEY,

                    nome TEXT NOT NULL UNIQUE
                        CHECK (LENGTH(TRIM(nome)) > 0),

                    descricao TEXT NOT NULL,

                    tipo_condicao TEXT NOT NULL
                        CHECK (tipo_condicao IN (
                            'ESTRATEGIAS_DISTINTAS',
                            'CATEGORIAS_DISTINTAS',
                            'ESTRATEGIAS_MESMA_CATEGORIA',
                            'PAISES_CONTROLADOS'
                        )),

                    valor_condicao INTEGER NOT NULL
                        CHECK (valor_condicao > 0),

                    valor_recompensa INTEGER NOT NULL
                        CHECK (valor_recompensa >= 0)
                )
                """;

        String sqlPartidaMarco = """
                CREATE TABLE IF NOT EXISTS partida_marco (
                    id_partida INTEGER NOT NULL,
                    id_marco INTEGER NOT NULL,

                    ciclo_concluido INTEGER NOT NULL
                        CHECK (ciclo_concluido >= 0),

                    PRIMARY KEY (id_partida, id_marco),

                    FOREIGN KEY (id_partida)
                        REFERENCES partida(id_partida),

                    FOREIGN KEY (id_marco)
                        REFERENCES marco_influencia(id_marco)
                )
                """;

        // INICIALIZAÇÃO DO BANCO

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Criação das tabelas.
                try (Statement statement =
                             connection.createStatement()) {

                    statement.execute(sqlPais);
                    statement.execute(sqlRecurso);
                    statement.execute(sqlTipoEstrategia);
                    statement.execute(sqlEstrategia);
                    statement.execute(sqlEstrategiaConexao);
                    statement.execute(sqlPartida);
                    statement.execute(sqlNoticia);
                    statement.execute(sqlPartidaNoticias);
                    statement.execute(sqlPartidaEstrategia);
                    statement.execute(sqlPartidaPais);
                    statement.execute(sqlMarcoInfluencia);
                    statement.execute(sqlPartidaMarco);
                }

                // MIGRAÇÕES DE COMPATIBILIDADE

                // Colunas antigas da tabela pais.
                adicionarColunaPaisSeAusente(
                        connection,
                        "populacao_total",
                        "INTEGER NOT NULL DEFAULT 0 "
                                + "CHECK (populacao_total >= 0)"
                );

                adicionarColunaPaisSeAusente(
                        connection,
                        "descricao",
                        "TEXT NOT NULL DEFAULT ''"
                );

                // Descrição dos tipos de estratégia.
                garantirDescricaoTipo(connection);

                // Renomeia a coluna antiga da população, se existir.
                garantirColunaNaoExpostos(connection);

                // Adiciona a coluna em_falencia na população, se não existir.
                adicionarColunaPartidaPaisFalenciaSeAusente(connection);
                adicionarEstadoSimulacaoPartidaPaisSeAusente(connection);

                // Remove Capital do catálogo antigo, se existir.
                removerCapitalEstrategia(connection);

                // SEEDERS

                PaisSeeder.popular(connection);

                RecursoSeeder.popular(connection);

                TipoEstrategiaSeeder.popular(connection);

                EstrategiaSeeder.popular(connection);

                EstrategiaConexaoSeeder.popular(connection);

                MarcoInfluenciaSeeder.popular(connection);

                // Verifica a integridade das FKs.
                verificarChavesEstrangeiras(connection);

                // Confirma a inicialização.
                connection.commit();

                System.out.println(
                        "Banco de dados inicializado com sucesso!"
                );

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException erroRollback) {
                    e.addSuppressed(erroRollback);
                }

                throw e;
            }
        }
    }

    // =====================================================
    // MIGRAÇÃO DA TABELA PARTIDA
    // =====================================================

    private static void migrarTabelaPartidaSeNecessario()
            throws SQLException {

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            String definicao = obterDefinicaoPartida(connection);

            // Banco novo: a tabela ainda não existe.
            if (definicao == null) {
                return;
            }

            boolean possuiFalencia =
                    definicao.contains("EM_FALENCIA");

            boolean possuiCapital = colunaExiste(
                    connection,
                    "partida",
                    "valor_capital"
            );

            // Estrutura já atualizada.
            if (possuiFalencia && !possuiCapital) {
                return;
            }

            // A tabela partida é referenciada por outras tabelas.
            // Desativamos as FKs antes da transação de migração.
            try (Statement statement =
                         connection.createStatement()) {

                statement.execute("PRAGMA foreign_keys = OFF");
            }

            // Confirma que a configuração foi aplicada.
            try (Statement statement =
                         connection.createStatement();
                 ResultSet rs = statement.executeQuery(
                         "PRAGMA foreign_keys")) {

                if (!rs.next() || rs.getInt(1) != 0) {
                    throw new SQLException(
                            "Não foi possível preparar a migração "
                                    + "da tabela partida."
                    );
                }
            }

            try {
                connection.setAutoCommit(false);

                try {
                    // Cria a estrutura nova.
                    executar(connection, """
                            CREATE TABLE partida_migracao_mvp (
                                id_partida INTEGER PRIMARY KEY,

                                id_pais_inicial INTEGER NOT NULL,

                                nome_empresa TEXT NOT NULL
                                    CHECK (
                                        LENGTH(TRIM(nome_empresa)) > 0
                                    ),

                                status TEXT NOT NULL
                                    DEFAULT 'EM_ANDAMENTO'
                                    CHECK (status IN (
                                        'EM_ANDAMENTO',
                                        'PAUSADO',
                                        'VITORIA',
                                        'DERROTA',
                                        'EM_FALENCIA'
                                    )),

                                ciclo INTEGER NOT NULL DEFAULT 0
                                    CHECK (ciclo >= 0),

                                valor_influencia INTEGER NOT NULL
                                    DEFAULT 0
                                    CHECK (valor_influencia >= 0),

                                FOREIGN KEY (id_pais_inicial)
                                    REFERENCES pais(id)
                            )
                            """);

                    // Preserva IDs e todos os dados usados no MVP.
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

                    // Substitui somente a estrutura antiga.
                    executar(connection, "DROP TABLE partida");

                    executar(connection, """
                            ALTER TABLE partida_migracao_mvp
                            RENAME TO partida
                            """);

                    // Confere os relacionamentos antes de salvar.
                    verificarChavesEstrangeiras(connection);

                    connection.commit();

                    System.out.println(
                            "Estrutura da tabela partida atualizada!"
                    );

                } catch (SQLException | RuntimeException e) {

                    try {
                        connection.rollback();
                    } catch (SQLException erroRollback) {
                        e.addSuppressed(erroRollback);
                    }

                    throw e;
                }

            } finally {

                // PRAGMA foreign_keys só pode ser reativado
                // fora de uma transação.
                connection.setAutoCommit(true);

                try (Statement statement =
                             connection.createStatement()) {

                    statement.execute("PRAGMA foreign_keys = ON");
                }
            }
        }
    }

    private static String obterDefinicaoPartida(
            Connection connection) throws SQLException {

        String sql = """
                SELECT sql
                FROM sqlite_master
                WHERE type = 'table'
                  AND name = 'partida'
                """;

        try (Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getString(1);
            }
        }

        return null;
    }

    // =====================================================
    // MIGRAÇÃO DE POPULAÇÃO
    // =====================================================

    private static void garantirColunaNaoExpostos(
            Connection connection) throws SQLException {

        boolean antiga = colunaExiste(
                connection,
                "partida_pais",
                "num_populacao"
        );

        boolean nova = colunaExiste(
                connection,
                "partida_pais",
                "num_nao_expostos"
        );

        if (antiga && nova) {
            throw new SQLException(
                    "A tabela partida_pais possui as duas colunas "
                            + "de população. Verifique a estrutura."
            );
        }

        if (antiga) {

            executar(connection, """
                    ALTER TABLE partida_pais
                    RENAME COLUMN num_populacao
                    TO num_nao_expostos
                    """);

        } else if (!nova) {

            throw new SQLException(
                    "A coluna num_nao_expostos não foi encontrada."
            );
        }
    }

    private static void adicionarColunaPartidaPaisFalenciaSeAusente(
            Connection connection) throws SQLException {

        if (!colunaExiste(
                connection,
                "partida_pais",
                "num_jogadores_em_falencia")) {

            executar(connection, """
                ALTER TABLE partida_pais
                ADD COLUMN num_jogadores_em_falencia
                INTEGER NOT NULL DEFAULT 0
                CHECK (num_jogadores_em_falencia >= 0)
                """);
        }
    }

    /** Colunas adicionadas pelo Motor de Simulação; segura para bancos antigos. */
    private static void adicionarEstadoSimulacaoPartidaPaisSeAusente(
            Connection connection) throws SQLException {
        if (!colunaExiste(connection, "partida_pais", "num_expostos_acumulado")) {
            executar(connection, """
                    ALTER TABLE partida_pais
                    ADD COLUMN num_expostos_acumulado INTEGER NOT NULL DEFAULT 0
                        CHECK (num_expostos_acumulado >= 0)
                    """);
        }
        if (!colunaExiste(connection, "partida_pais", "ativo")) {
            executar(connection, """
                    ALTER TABLE partida_pais
                    ADD COLUMN ativo INTEGER NOT NULL DEFAULT 0
                        CHECK (ativo IN (0, 1))
                    """);
        }
    }

    // =====================================================
    // REMOÇÃO DO CAPITAL
    // =====================================================

    private static void removerCapitalEstrategia(
            Connection connection) throws SQLException {

        if (colunaExiste(
                connection,
                "estrategia",
                "custo_capital")) {

            executar(connection, """
                    ALTER TABLE estrategia
                    DROP COLUMN custo_capital
                    """);
        }
    }

    // =====================================================
    // MIGRAÇÕES ANTIGAS
    // =====================================================

    private static void garantirDescricaoTipo(
            Connection connection) throws SQLException {

        if (!colunaExiste(
                connection,
                "tipo_estrategia",
                "descricao")) {

            executar(connection, """
                    ALTER TABLE tipo_estrategia
                    ADD COLUMN descricao TEXT NOT NULL DEFAULT ''
                    """);
        }
    }

    private static void adicionarColunaPaisSeAusente(
            Connection connection,
            String nomeColuna,
            String definicao) throws SQLException {

        if (!colunaExiste(
                connection,
                "pais",
                nomeColuna)) {

            String sql = "ALTER TABLE pais ADD COLUMN "
                    + nomeColuna + " " + definicao;

            executar(connection, sql);
        }
    }

    // =====================================================
    // MÉTODOS AUXILIARES
    // =====================================================

    private static boolean colunaExiste(
            Connection connection,
            String tabela,
            String coluna) throws SQLException {

        // Nomes das tabelas definidos internamente no projeto.
        String sql = "PRAGMA table_info(" + tabela + ")";

        try (Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            while (rs.next()) {

                if (coluna.equalsIgnoreCase(
                        rs.getString("name"))) {

                    return true;
                }
            }
        }

        return false;
    }

    private static void verificarChavesEstrangeiras(
            Connection connection) throws SQLException {

        try (Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "PRAGMA foreign_key_check")) {

            if (rs.next()) {
                throw new SQLException(
                        "Violação de chave estrangeira na tabela: "
                                + rs.getString("table")
                );
            }
        }
    }

    private static void executar(
            Connection connection,
            String sql) throws SQLException {

        try (Statement statement =
                     connection.createStatement()) {

            statement.execute(sql);
        }
    }
}