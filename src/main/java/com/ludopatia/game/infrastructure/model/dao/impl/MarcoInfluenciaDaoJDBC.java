package com.ludopatia.game.infrastructure.model.dao.impl;

import com.ludopatia.game.infrastructure.model.dao.MarcoInfluenciaDao;
import com.ludopatia.game.infrastructure.model.entities.MarcoInfluencia;
import com.ludopatia.game.infrastructure.model.entities.TipoCondicaoMarco;
import com.ludopatia.game.infrastructure.model.entities.EstadoMarco;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class MarcoInfluenciaDaoJDBC implements MarcoInfluenciaDao {

    private final Connection connection;

    public MarcoInfluenciaDaoJDBC(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    @Override
    public List<MarcoInfluencia> listarTodos()
            throws SQLException {

        String sql = """
                SELECT id_marco, nome, descricao,
                       tipo_condicao, valor_condicao,
                       valor_recompensa
                FROM marco_influencia
                ORDER BY id_marco
                """;

        List<MarcoInfluencia> marcos = new ArrayList<>();

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                marcos.add(mapearMarco(rs));
            }
        }

        return marcos;
    }

    @Override
    public Optional<MarcoInfluencia> buscarPorId(long id)
            throws SQLException {

        String sql = """
                SELECT id_marco, nome, descricao,
                       tipo_condicao, valor_condicao,
                       valor_recompensa
                FROM marco_influencia
                WHERE id_marco = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet rs = statement.executeQuery()) {

                if (rs.next()) {
                    return Optional.of(mapearMarco(rs));
                }
            }
        }

        return Optional.empty();
    }

    private MarcoInfluencia mapearMarco(ResultSet rs)
            throws SQLException {

        TipoCondicaoMarco tipo;

        try {
            tipo = TipoCondicaoMarco.valueOf(
                    rs.getString("tipo_condicao")
            );
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new SQLException(
                    "Tipo de condição inválido no banco.", e
            );
        }

        return new MarcoInfluencia(
                rs.getLong("id_marco"),
                rs.getString("nome"),
                rs.getString("descricao"),
                tipo,
                rs.getInt("valor_condicao"),
                rs.getInt("valor_recompensa")
        );
    }


    @Override
    public List<EstadoMarco> listarEstadosPorPartida(
            long idPartida) throws SQLException {

        String sql = """
            SELECT
                m.id_marco,
                m.nome,
                m.descricao,
                m.tipo_condicao,
                m.valor_condicao,
                m.valor_recompensa,
                pm.id_marco AS marco_conquistado,
                pm.ciclo_concluido
            FROM marco_influencia m
            LEFT JOIN partida_marco pm
                ON pm.id_marco = m.id_marco
               AND pm.id_partida = ?
            ORDER BY m.id_marco
            """;

        List<EstadoMarco> estados = new ArrayList<>();

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, idPartida);

            try (ResultSet rs = statement.executeQuery()) {

                while (rs.next()) {

                    // Reaproveita o mapeamento já existente.
                    MarcoInfluencia marco = mapearMarco(rs);

                    boolean conquistado =
                            rs.getObject("marco_conquistado") != null;

                    Integer cicloConquista = null;

                    if (conquistado) {
                        cicloConquista = rs.getInt("ciclo_concluido");
                    }

                    estados.add(new EstadoMarco(
                            marco,
                            conquistado,
                            cicloConquista
                    ));
                }
            }
        }

        return estados;
    }

}
