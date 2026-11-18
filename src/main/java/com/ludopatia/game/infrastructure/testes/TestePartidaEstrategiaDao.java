
package com.ludopatia.game.infrastructure.testes;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.database.DatabaseInitializer;

import com.ludopatia.game.infrastructure.model.dao.PartidaDao;
import com.ludopatia.game.infrastructure.model.dao.PartidaEstrategiaDao;

import com.ludopatia.game.infrastructure.model.dao.impl.PartidaDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.PartidaEstrategiaDaoJDBC;

import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.PartidaEstrategia;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;

import java.sql.Connection;
import java.sql.SQLException;

public class TestePartidaEstrategiaDao {

    public static void main(String[] args) {

        try {
            DatabaseInitializer.inicializar();

            try (Connection connection =
                         ConnectionFactory.getConnection()) {

                connection.setAutoCommit(false);

                try {
                    PartidaDao partidaDao =
                            new PartidaDaoJDBC(connection);

                    PartidaEstrategiaDao estrategiaDao =
                            new PartidaEstrategiaDaoJDBC(connection);

                    // Cria uma partida temporária.
                    // Agora sem o atributo Capital.
                    Partida partida = new Partida(
                            0L,
                            1,
                            "Empresa Teste",
                            StatusPartida.EM_ANDAMENTO,
                            0,
                            10
                    );

                    int idPartida = partidaDao.criar(partida);

                    // IDs 1 e 2 são estratégias do catálogo.
                    estrategiaDao.adicionar(
                            new PartidaEstrategia(idPartida, 1L)
                    );

                    estrategiaDao.adicionar(
                            new PartidaEstrategia(idPartida, 2L)
                    );

                    int quantidade = estrategiaDao
                            .listarPorPartida(idPartida)
                            .size();

                    System.out.println(
                            "Estratégias registradas: " + quantidade
                    );

                    boolean existe = estrategiaDao.existe(
                            idPartida,
                            1L
                    );

                    System.out.println(
                            "Estratégia 1 existe: " + existe
                    );

                    boolean removida = estrategiaDao.remover(
                            idPartida,
                            2L
                    );

                    System.out.println(
                            "Estratégia 2 removida: " + removida
                    );

                    int restantes = estrategiaDao
                            .listarPorPartida(idPartida)
                            .size();

                    System.out.println(
                            "Estratégias restantes: " + restantes
                    );

                    // Verifica os resultados do teste.
                    if (quantidade != 2 ||
                            !existe ||
                            !removida ||
                            restantes != 1) {

                        throw new IllegalStateException(
                                "Falha no teste de PartidaEstrategia."
                        );
                    }

                    System.out.println(
                            "Teste concluído com sucesso!"
                    );

                } finally {
                    // Desfaz todos os dados temporários.
                    connection.rollback();
                }
            }

        } catch (SQLException | RuntimeException e) {

            System.err.println(
                    "Erro no teste de PartidaEstrategia:"
            );

            e.printStackTrace();
        }
    }
}
