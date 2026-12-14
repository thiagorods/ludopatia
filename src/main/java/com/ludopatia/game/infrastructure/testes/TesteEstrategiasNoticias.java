package com.ludopatia.game.infrastructure.testes;

import com.ludopatia.game.infrastructure.database.DatabaseInitializer;
import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;
import com.ludopatia.game.service.EstrategiaService;
import com.ludopatia.game.service.NoticiaService;
import com.ludopatia.game.service.PartidaService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Executar no IntelliJ: usa um banco temporário, nunca o ludopatia.db pessoal. */
public class TesteEstrategiasNoticias {
    public static void main(String[] args) throws Exception {
        Path pasta = Files.createTempDirectory("ludopatia-teste-");
        String home = System.getProperty("user.home");
        try {
            // ConnectionFactory lê user.home na primeira utilização desta JVM.
            System.setProperty("user.home", pasta.toString());
            DatabaseInitializer.inicializar();
            PartidaService partidas = new PartidaService();
            EstrategiaService estrategias = new EstrategiaService();
            NoticiaService noticias = new NoticiaService();
            EstadoPartida estado = partidas.criarPartida("Teste integração", 1);
            long id = estado.getPartida().getId();
            verificar(estrategias.listarEstrategias().size() == 30, "Catálogo incompleto.");
            verificar(estado.getPaises().size() == 10, "Países incompletos.");

            // Verifica a transação de compra e a recompensa inicial já prevista no catálogo.
            long idRaiz = 1;
            int custo = estrategias.listarEstrategias().stream().filter(e -> e.getId() == idRaiz)
                    .findFirst().orElseThrow().getCustoInfluencia();
            int saldoAntes = estado.getPartida().getValorInfluencia();
            esperarBloqueio(() -> estrategias.ativarEstrategia(id, 2));
            estado = estrategias.ativarEstrategia(id, idRaiz);
            int saldoDepois = saldoAntes - custo + 2; // marco Primeiro Investimento do catálogo atual
            verificar(estado.getEstrategias().size() == 1, "Registro de ativação ausente.");
            verificar(estado.getPartida().getValorInfluencia() == saldoDepois, "Saldo incorreto.");
            esperarBloqueio(() -> estrategias.ativarEstrategia(id, idRaiz));
            estado = partidas.recuperarPartida(id);
            verificar(estado.getEstrategias().size() == 1
                    && estado.getPartida().getValorInfluencia() == saldoDepois, "Ativação duplicada.");
            // Saldo zero para confirmar rejeição sem depender do balanceamento da simulação.
            Partida p = estado.getPartida();
            estado.setPartida(new Partida(p.getId(), p.getIdPaisInicial(), p.getNomeEmpresa(),
                    p.getStatus(), p.getCiclo(), 0));
            partidas.salvarPartida(estado);
            esperarBloqueio(() -> estrategias.ativarEstrategia(id, 2));
            estado = partidas.recuperarPartida(id);
            verificar(estado.getEstrategias().size() == 1 && estado.getPartida().getValorInfluencia() == 0,
                    "Uma operação rejeitada alterou a partida.");
            System.out.println("Ativação, saldo, bloqueios e persistência: OK");

            // Não executa a matemática da simulação: usa estados fixos para testar as notícias.
            estado = partidas.salvarCiclo(estado);
            verificar(estado.getNoticias().size() == 1, "Notícia inicial ausente.");
            estado = partidas.salvarCiclo(estado);
            verificar(estado.getNoticias().size() == 1, "Notícia inicial duplicada.");
            estado = partidas.salvarCiclo(comCiclo(estado, 4, StatusPartida.EM_ANDAMENTO));
            verificar(estado.getNoticias().size() == 1, "Intervalo de notícias ignorado.");
            estado = partidas.salvarCiclo(comCiclo(estado, 5, StatusPartida.EM_ANDAMENTO));
            verificar(estado.getNoticias().size() == 2, "Notícia do ciclo 5 ausente.");
            estado = partidas.salvarCiclo(comCiclo(estado, 10, StatusPartida.EM_ANDAMENTO));
            verificar(estado.getNoticias().size() == 3, "Notícia do ciclo 10 ausente.");
            estado = partidas.salvarCiclo(comCiclo(estado, 11, StatusPartida.EM_FALENCIA));
            verificar(estado.getNoticias().size() == 4, "Notícia de encerramento ausente.");
            estado = partidas.recuperarPartida(id);
            List<NoticiaService.NoticiaExibida> recentes = noticias.listarRecentes(estado);
            verificar(recentes.size() == 3 && recentes.get(0).ciclo() == 11
                    && recentes.get(0).noticia().getTipo().equals("ENCERRAMENTO"), "Ordem/tipo das notícias incorretos.");
            verificar(recentes.stream().map(n -> n.noticia().getTitulo()).distinct().count() == 3,
                    "Manchetes recentes repetidas.");
            esperarBloqueio(() -> estrategias.ativarEstrategia(id, 2));
            System.out.println("Notícias, intervalo, histórico e encerramento: OK");
            System.out.println("Teste de integração concluído com sucesso!");
        } finally {
            System.setProperty("user.home", home);
            try (var arquivos = Files.walk(pasta)) {
                for (Path arquivo : arquivos.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(arquivo);
                }
            }
        }
    }

    private static EstadoPartida comCiclo(EstadoPartida estado, int ciclo, StatusPartida status) {
        Partida p = estado.getPartida();
        Partida nova = new Partida(p.getId(), p.getIdPaisInicial(), p.getNomeEmpresa(),
                status, ciclo, p.getValorInfluencia());
        return new EstadoPartida(nova, estado.getPaises(), estado.getEstrategias(),
                estado.getNoticias(), estado.getMarcosInfluencia());
    }

    private interface Operacao { void executar() throws Exception; }

    private static void esperarBloqueio(Operacao operacao) throws Exception {
        try {
            operacao.executar();
        } catch (IllegalStateException esperado) {
            return;
        }
        throw new IllegalStateException("Uma ativação inválida foi permitida.");
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new IllegalStateException(mensagem);
    }
}
