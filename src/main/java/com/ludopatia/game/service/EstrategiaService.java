package com.ludopatia.game.service;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.model.dao.impl.EstrategiaConexaoDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.EstrategiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.TipoEstrategiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.EstrategiaConexao;
import com.ludopatia.game.infrastructure.model.entities.TipoEstrategia;
import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.PartidaEstrategia;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;
import com.ludopatia.game.infrastructure.model.dao.impl.PartidaDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.PartidaEstrategiaDaoJDBC;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Consulta o catálogo de estratégias (as árvores). O que o jogador já comprou fica na partida. */
public class EstrategiaService {

    public List<TipoEstrategia> listarTipos() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new TipoEstrategiaDaoJDBC(connection).listarTodos();
        }
    }

    public List<Estrategia> listarEstrategias() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new EstrategiaDaoJDBC(connection).listarTodas();
        }
    }

    /** Cada conexão significa "a origem libera o destino" (pré-requisito). */
    public List<EstrategiaConexao> listarConexoes() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new EstrategiaConexaoDaoJDBC(connection).listarTodas();
        }
    }
    /** Ativa uma opção do catálogo usando exclusivamente os pontos virtuais da partida. */
    public EstadoPartida ativarEstrategia(long idPartida, long idEstrategia)
            throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                var partidaDao = new PartidaDaoJDBC(connection);
                var adquiridasDao = new PartidaEstrategiaDaoJDBC(connection);
                Partida partida = partidaDao.buscarPorId(idPartida)
                        .orElseThrow(() -> new IllegalArgumentException("Partida não encontrada."));
                Estrategia estrategia = new EstrategiaDaoJDBC(connection)
                        .buscarPorId(idEstrategia)
                        .orElseThrow(() -> new IllegalArgumentException("Estratégia não encontrada."));
                List<PartidaEstrategia> adquiridas = adquiridasDao.listarPorPartida(idPartida);
                List<EstrategiaConexao> conexoes = new EstrategiaConexaoDaoJDBC(connection)
                        .listarPorDestino(idEstrategia);

                String impedimento = motivoBloqueio(partida, estrategia, adquiridas, conexoes);
                if (impedimento != null) {
                    throw new IllegalStateException(impedimento);
                }

                Partida atualizada = new Partida(partida.getId(), partida.getIdPaisInicial(),
                        partida.getNomeEmpresa(), partida.getStatus(), partida.getCiclo(),
                        partida.getValorInfluencia() - estrategia.getCustoInfluencia());
                if (!partidaDao.atualizar(atualizada)) {
                    throw new SQLException("Não foi possível atualizar o saldo de Influência.");
                }
                adquiridasDao.adicionar(new PartidaEstrategia(idPartida, idEstrategia));
                new MarcoInfluenciaService(connection).avaliarEConceder(idPartida, partida.getCiclo(), null);
                EstadoPartida estado = new PartidaService().carregarEstadoPartida(connection, idPartida);
                connection.commit();
                return estado;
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

    /** Regra compartilhada pela tela e pelo serviço; null significa que pode ativar. */
    public static String motivoBloqueio(Partida partida, Estrategia estrategia,
                                        List<PartidaEstrategia> adquiridas, List<EstrategiaConexao> conexoes) {
        if (partida == null) return "Escolha o país inicial antes de ativar uma estratégia.";
        if (adquiridas.stream().anyMatch(e -> e.getIdEstrategia() == estrategia.getId())) {
            return "Estratégia já adquirida.";
        }
        if (partida.getStatus() != StatusPartida.EM_ANDAMENTO) {
            return "A partida não está em andamento.";
        }
        // O projeto já usa a regra de uma origem adquirida (qualquer uma).
        var origens = conexoes.stream()
                .filter(c -> c.getIdEstrategiaDestino() == estrategia.getId()).toList();
        if (!origens.isEmpty() && origens.stream().noneMatch(c -> adquiridas.stream()
                .anyMatch(e -> e.getIdEstrategia() == c.getIdEstrategiaOrigem()))) {
            return "Pré-requisito ainda não adquirido.";
        }
        if (partida.getValorInfluencia() < estrategia.getCustoInfluencia()) {
            return "Influência insuficiente.";
        }
        return null;
    }
}
