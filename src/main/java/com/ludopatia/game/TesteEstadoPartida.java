
package com.ludopatia.game;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.database.DatabaseInitializer;

import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.PartidaPais;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;

import com.ludopatia.game.service.PartidaService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TesteEstadoPartida {

    public static void main(String[] args) {

        int idPartida = 0;

        try {
            DatabaseInitializer.inicializar();

            PartidaService service = new PartidaService();

            // 1. Cria uma partida temporária no Brasil.
            Partida partidaCriada = service.criarPartida(
                    "Empresa Teste Salvamento",
                    1
            );

            idPartida = Math.toIntExact(partidaCriada.getId());

            System.out.println(
                    "Partida criada! ID: " + idPartida
            );

            // 2. Recupera o estado inicial da partida.
            EstadoPartida inicial =
                    service.recuperarPartida(idPartida);

            Partida partida = inicial.getPartida();

            // Verifica se todos os países foram inicializados.
            if (inicial.getPaises().size() != 10) {
                throw new IllegalStateException(
                        "A partida deveria iniciar com 10 países."
                );
            }

            // 3. Localiza o país inicialmente escolhido.
            PartidaPais paisInicial = inicial.getPaises()
                    .stream()
                    .filter(pais ->
                            pais.getIdPais() == partida.getIdPaisInicial()
                    )
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "O país inicial não foi encontrado."
                    ));

            long populacaoInicial =
                    paisInicial.getNumNaoExpostos();

            if (populacaoInicial < 1000) {
                throw new IllegalStateException(
                        "População insuficiente para o teste."
                );
            }

            System.out.println(
                    "População inicial: " + populacaoInicial
            );

            System.out.println(
                    "Países inicializados: "
                            + inicial.getPaises().size()
            );

            // 4. Copia os estados dos 10 países.
            List<PartidaPais> paisesAtualizados =
                    new ArrayList<>(inicial.getPaises());

            // Simula uma alteração no país inicial:
            // 1000 pessoas deixam o estado "não expostos"
            // e passam para o estado "expostos".
            PartidaPais estadoPaisAtualizado = new PartidaPais(
                    idPartida,
                    paisInicial.getIdPais(),
                    populacaoInicial - 1000,
                    paisInicial.getNumExpostos() + 1000,
                    paisInicial.getNumJogadores(),
                    paisInicial.getNumJogadoresRecorrentes(),
                    paisInicial.getNumJogadoresEmRisco(),
                    paisInicial.getNumRecuperados(),
                    paisInicial.getValorReacaoPais()
            );

            // Substitui apenas o país escolhido.
            // Os outros nove permanecem inalterados.
            paisesAtualizados.replaceAll(pais ->
                    pais.getIdPais() == paisInicial.getIdPais()
                            ? estadoPaisAtualizado
                            : pais
            );

            // 5. Avança a partida para o ciclo 1.
            Partida partidaAtualizada = new Partida(
                    partida.getId(),
                    partida.getIdPaisInicial(),
                    partida.getNomeEmpresa(),
                    partida.getStatus(),
                    1,
                    partida.getValorInfluencia()
            );

            // 6. Monta o estado completo para salvar.
            EstadoPartida novoEstado = new EstadoPartida(
                    partidaAtualizada,
                    paisesAtualizados,
                    inicial.getEstrategias(),
                    inicial.getNoticias(),
                    inicial.getMarcosInfluencia()
            );

            // 7. Salva o estado completo.
            service.salvarPartida(novoEstado);

            // Repete o salvamento para verificar
            // se os registros não são duplicados.
            service.salvarPartida(novoEstado);

            // 8. Recupera novamente os dados do SQLite.
            EstadoPartida recuperado =
                    service.recuperarPartida(idPartida);

            System.out.println("-----------------------------");

            System.out.println(
                    "Empresa: "
                            + recuperado.getPartida().getNomeEmpresa()
            );

            System.out.println(
                    "Ciclo: "
                            + recuperado.getPartida().getCiclo()
            );

            System.out.println(
                    "Influência: "
                            + recuperado.getPartida().getValorInfluencia()
            );

            System.out.println(
                    "Países registrados: "
                            + recuperado.getPaises().size()
            );

            System.out.println(
                    "Estratégias: "
                            + recuperado.getEstrategias().size()
            );

            System.out.println(
                    "Notícias: "
                            + recuperado.getNoticias().size()
            );

            System.out.println(
                    "Marcos disponíveis: "
                            + recuperado.getMarcosInfluencia().size()
            );

            // Verifica se os 10 países foram recuperados.
            if (recuperado.getPaises().size() != 10) {
                throw new IllegalStateException(
                        "A recuperação deveria retornar 10 países."
                );
            }

            // 9. Localiza novamente o país inicial.
            PartidaPais paisRecuperado = recuperado.getPaises()
                    .stream()
                    .filter(pais ->
                            pais.getIdPais()
                                    == recuperado.getPartida().getIdPaisInicial()
                    )
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "O país inicial não foi recuperado."
                    ));

            System.out.println(
                    "População não exposta: "
                            + paisRecuperado.getNumNaoExpostos()
            );

            System.out.println(
                    "Expostos: "
                            + paisRecuperado.getNumExpostos()
            );

            // 10. Valida os valores recuperados.
            if (recuperado.getPartida().getCiclo() != 1 ||
                    recuperado.getMarcosInfluencia().size() != 12 ||
                    recuperado.getPartida().getValorInfluencia()
                            != partidaAtualizada.getValorInfluencia() ||
                    paisRecuperado.getNumNaoExpostos()
                            != populacaoInicial - 1000 ||
                    paisRecuperado.getNumExpostos()
                            != paisInicial.getNumExpostos() + 1000) {

                throw new IllegalStateException(
                        "Falha ao salvar ou recuperar a partida."
                );
            }

            // Verifica se os outros nove países
            // não tiveram suas populações modificadas.
            for (PartidaPais paisOriginal : inicial.getPaises()) {

                if (paisOriginal.getIdPais() == paisInicial.getIdPais()) {
                    continue;
                }

                PartidaPais paisSalvo = recuperado.getPaises()
                        .stream()
                        .filter(p ->
                                p.getIdPais() == paisOriginal.getIdPais()
                        )
                        .findFirst()
                        .orElseThrow();

                if (paisSalvo.getNumNaoExpostos()
                        != paisOriginal.getNumNaoExpostos()) {

                    throw new IllegalStateException(
                            "A população de outro país foi alterada."
                    );
                }
            }

            System.out.println("-----------------------------");
            System.out.println(
                    "Salvamento e recuperação funcionando!"
            );

            // 11. Testa o novo status EM_FALENCIA.
            Partida partidaEmFalencia = new Partida(
                    recuperado.getPartida().getId(),
                    recuperado.getPartida().getIdPaisInicial(),
                    recuperado.getPartida().getNomeEmpresa(),
                    StatusPartida.EM_FALENCIA,
                    recuperado.getPartida().getCiclo(),
                    recuperado.getPartida().getValorInfluencia()
            );

            EstadoPartida estadoFalencia = new EstadoPartida(
                    partidaEmFalencia,
                    recuperado.getPaises(),
                    recuperado.getEstrategias(),
                    recuperado.getNoticias(),
                    recuperado.getMarcosInfluencia()
            );

            service.salvarPartida(estadoFalencia);

            EstadoPartida recuperadoFalencia =
                    service.recuperarPartida(idPartida);

            if (recuperadoFalencia.getPartida().getStatus()
                    != StatusPartida.EM_FALENCIA) {

                throw new IllegalStateException(
                        "Falha ao salvar o estado EM_FALENCIA."
                );
            }

            System.out.println(
                    "Status recuperado: "
                            + recuperadoFalencia.getPartida().getStatus()
            );

            System.out.println("-----------------------------");
            System.out.println(
                    "Teste de EstadoPartida concluído com sucesso!"
            );

        } catch (SQLException | RuntimeException e) {

            System.err.println(
                    "Erro no teste de EstadoPartida:"
            );

            e.printStackTrace();

        } finally {

            // Remove somente a partida temporária criada.
            if (idPartida > 0) {

                try {
                    removerPartidaTeste(idPartida);

                } catch (SQLException e) {

                    System.err.println(
                            "Não foi possível limpar a partida de teste."
                    );

                    e.printStackTrace();
                }
            }
        }
    }

    private static void removerPartidaTeste(long idPartida)
            throws SQLException {

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Remove primeiro os registros dependentes.
                List<String> tabelas = List.of(
                        "partida_marco",
                        "partida_noticias",
                        "partida_estrategia",
                        "partida_pais",
                        "partida"
                );

                for (String tabela : tabelas) {

                    String sql = "DELETE FROM " + tabela
                            + " WHERE id_partida = ?";

                    try (PreparedStatement statement =
                                 connection.prepareStatement(sql)) {

                        statement.setLong(1, idPartida);
                        statement.executeUpdate();
                    }
                }

                connection.commit();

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
}
