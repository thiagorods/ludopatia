package com.ludopatia.game.engine;

import com.ludopatia.game.engine.CalculadoraBonusEstrategias.Bonus;
import com.ludopatia.game.infrastructure.model.entities.*;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Um ciclo = uma transformação matemática independente de tempo e de interface.
 * Não possui referências à SessaoPartida, SQLite, FXGL nem JavaFX.
 * A aleatoriedade só é usada nas tentativas internacionais e pode ser injetada
 * com semente conhecida nos testes.
 */
public final class MotorSimulacao {
    private final Map<Integer, Pais> paisesPorId;
    private final Map<Integer, List<Integer>> conexoes;
    private final CalculadoraBonusEstrategias calculadoraBonus;
    private final DoubleSupplier aleatorio;

    public MotorSimulacao(Map<Integer, Pais> paises,
                          Map<Integer, List<Integer>> conexoes,
                          Collection<Estrategia> catalogoEstrategias) {
        this(paises, conexoes, catalogoEstrategias,
                () -> ThreadLocalRandom.current().nextDouble());
    }

    public MotorSimulacao(Map<Integer, Pais> paises,
                          Map<Integer, List<Integer>> conexoes,
                          Collection<Estrategia> catalogoEstrategias,
                          DoubleSupplier aleatorio) {
        this.paisesPorId = Map.copyOf(Objects.requireNonNull(paises));
        this.aleatorio = Objects.requireNonNull(aleatorio);
        this.calculadoraBonus = new CalculadoraBonusEstrategias(
                Objects.requireNonNull(catalogoEstrategias));
        Objects.requireNonNull(conexoes);
        Map<Integer, List<Integer>> copia = new HashMap<>();
        conexoes.forEach((origem, vizinhos) -> {
            if (!this.paisesPorId.containsKey(origem) || vizinhos == null
                    || new HashSet<>(vizinhos).size() != vizinhos.size()) {
                throw new IllegalArgumentException("Conexões inválidas de " + origem);
            }
            for (Integer vizinho : vizinhos) {
                if (!this.paisesPorId.containsKey(vizinho) || vizinho.equals(origem)) {
                    throw new IllegalArgumentException("Vizinho inválido de " + origem);
                }
            }
            copia.put(origem, List.copyOf(vizinhos));
        });
        if (!copia.keySet().equals(this.paisesPorId.keySet())) {
            throw new IllegalArgumentException("Grafo e catálogo não têm os mesmos países");
        }
        this.conexoes = Map.copyOf(copia);
    }

    /**
     * Aplica a semente de 1% uma só vez; NÃO incrementa o ciclo.
     * Ao recuperar uma partida já ativa, não duplica a semente.
     * Partidas antigas em ciclo > 0 sem marcador de ativação requerem migração
     * de dados histórica, impossível de inferir com segurança.
     */
    public EstadoPartida inicializarPartida(EstadoPartida estadoAtual) {
        validarEstado(estadoAtual);
        Partida partida = estadoAtual.getPartida();
        if (partida.getStatus() != StatusPartida.EM_ANDAMENTO) {
            throw new IllegalStateException("Não é possível iniciar uma partida encerrada/pausada");
        }
        Pais paisInicial = paisesPorId.get(partida.getIdPaisInicial());
        if (paisInicial == null || paisInicial.getNome().equalsIgnoreCase("China")) {
            throw new IllegalArgumentException("País inicial inválido (China não é permitida)");
        }
        PartidaPais estadoInicial = estadoAtual.buscarPaisPorId(partida.getIdPaisInicial())
                .orElseThrow(() -> new IllegalStateException("País inicial sem estado"));
        if (estadoInicial.isAtivo()) return estadoAtual;
        if (partida.getCiclo() > 0) {
            throw new IllegalStateException("Partida antiga sem países ativos: não é possível reconstruir o histórico");
        }
        if (estadoAtual.getPaises().stream().anyMatch(PartidaPais::isAtivo)) {
            throw new IllegalStateException("Outro país ativo antes do inicial");
        }
        PartidaPais semeado = ativar(estadoInicial, paisInicial);
        List<PartidaPais> novosPaises = new ArrayList<>();
        for (PartidaPais p : estadoAtual.getPaises()) {
            novosPaises.add(p.getIdPais() == partida.getIdPaisInicial() ? semeado : p);
        }
        return copiarEstado(estadoAtual, partida, novosPaises);
    }

    /** Executa exatamente UM ciclo; o chamador decide quando persistir/publicar. */
    public ResultadoCiclo executarCiclo(EstadoPartida estadoAtual) {
        validarEstado(estadoAtual);
        Partida partida = estadoAtual.getPartida();
        if (partida.getStatus() != StatusPartida.EM_ANDAMENTO) {
            throw new IllegalStateException("A simulação não está em andamento");
        }
        if (partida.getCiclo() >= ConfiguracaoSimulacao.CICLOS_MAXIMOS) {
            throw new IllegalStateException("Limite de ciclos já atingido");
        }
        if (estadoAtual.getPaises().stream().noneMatch(PartidaPais::isAtivo)) {
            throw new IllegalStateException("A semente inicial ainda não foi aplicada");
        }
        Bonus bonus = calculadoraBonus.calcular(estadoAtual.getEstrategias());
        Map<Integer, PartidaPais> atualizados = new HashMap<>();
        Set<Integer> ativosNoInicio = new HashSet<>();
        for (PartidaPais antes : estadoAtual.getPaises()) {
            Pais pais = paisesPorId.get(antes.getIdPais());
            ProcessadorTransicoes.validarTotal(antes, pais.getPopulacaoTotal());
            if (antes.isAtivo()) {
                ativosNoInicio.add(antes.getIdPais());
                var probabilidades = CalculadoraProbabilidades.calcular(pais, antes, bonus);
                atualizados.put(antes.getIdPais(), ProcessadorTransicoes.processar(
                        antes, probabilidades, pais.getPopulacaoTotal()));
            } else {
                atualizados.put(antes.getIdPais(), antes);
            }
        }

        List<EventoExpansao> expansoes = new ArrayList<>();
        // A expansão é calculada APÓS as transições. Somente os países já
        // ativos no início deste ciclo originam tentativas neste ciclo.
        List<Integer> origens = ativosNoInicio.stream().sorted().toList();
        for (int origemId : origens) {
            PartidaPais origem = atualizados.get(origemId);
            Pais paisOrigem = paisesPorId.get(origemId);
            if (origem.getNumExpostosAcumulado()
                    < ConfiguracaoSimulacao.minimoExposicaoParaExpandir(paisOrigem.getPopulacaoTotal())) {
                continue;
            }
            List<Integer> vizinhos = conexoes.get(origemId);
            if (vizinhos.isEmpty()) continue;
            int destinoId = vizinhos.get(indiceAleatorio(vizinhos.size()));
            PartidaPais destino = atualizados.get(destinoId);
            if (destino.isAtivo()) continue;
            double probabilidade = CalculadoraProbabilidades.probabilidadeExpansao(
                    paisOrigem, paisesPorId.get(destinoId));
            if (proximoAleatorio() < probabilidade) {
                atualizados.put(destinoId, ativar(destino, paisesPorId.get(destinoId)));
                expansoes.add(new EventoExpansao(origemId, destinoId));
            }
        }

        List<PartidaPais> novosPaises = new ArrayList<>();
        Set<Integer> dominados = new HashSet<>();
        for (PartidaPais original : estadoAtual.getPaises()) {
            PartidaPais p = atualizados.get(original.getIdPais());
            Pais pais = paisesPorId.get(original.getIdPais());
            ProcessadorTransicoes.validarTotal(p, pais.getPopulacaoTotal());
            novosPaises.add(p);
            if (p.getNumJogadoresEmFalencia() >=
                    ConfiguracaoSimulacao.minimoFalenciaParaDominar(pais.getPopulacaoTotal())) {
                dominados.add(p.getIdPais());
            }
        }
        int novoCiclo = partida.getCiclo() + 1;
        StatusPartida status = dominados.size() >= ConfiguracaoSimulacao.PAISES_PARA_VITORIA
                ? StatusPartida.VITORIA
                : novoCiclo >= ConfiguracaoSimulacao.CICLOS_MAXIMOS
                ? StatusPartida.DERROTA : StatusPartida.EM_ANDAMENTO;
        Partida novaPartida = new Partida(partida.getId(), partida.getIdPaisInicial(),
                partida.getNomeEmpresa(), status, novoCiclo, partida.getValorInfluencia());
        return new ResultadoCiclo(copiarEstado(estadoAtual, novaPartida, novosPaises), expansoes, dominados);
    }

    private int indiceAleatorio(int tamanho) {
        return Math.min(tamanho - 1, (int) (proximoAleatorio() * tamanho));
    }

    private double proximoAleatorio() {
        double u = aleatorio.getAsDouble();
        if (!Double.isFinite(u) || u < 0 || u >= 1) {
            throw new IllegalStateException("Gerador aleatório deve retornar [0, 1)");
        }
        return u;
    }

    private PartidaPais ativar(PartidaPais antes, Pais pais) {
        if (antes.isAtivo()) return antes;
        long semente = ConfiguracaoSimulacao.pessoasSemente(pais.getPopulacaoTotal());
        if (semente > antes.getNumNaoExpostos()) {
            throw new IllegalStateException("Não expostos insuficientes para ativação");
        }
        long naoExpostos = antes.getNumNaoExpostos() - semente;
        long expostos = Math.addExact(antes.getNumExpostos(), semente);
        long acumulado = Math.addExact(antes.getNumExpostosAcumulado(), semente);
        PartidaPais inicializado = new PartidaPais(Math.toIntExact(antes.getIdPartida()), antes.getIdPais(),
                naoExpostos, expostos, antes.getNumJogadores(), antes.getNumJogadoresRecorrentes(),
                antes.getNumJogadoresEmRisco(), antes.getNumJogadoresEmFalencia(), antes.getNumRecuperados(),
                acumulado, true, null);
        double reacao = CalculadoraProbabilidades.reacaoPercentual(inicializado, pais.getPopulacaoTotal());
        PartidaPais ativado = new PartidaPais(Math.toIntExact(antes.getIdPartida()), antes.getIdPais(),
                naoExpostos, expostos, antes.getNumJogadores(), antes.getNumJogadoresRecorrentes(),
                antes.getNumJogadoresEmRisco(), antes.getNumJogadoresEmFalencia(), antes.getNumRecuperados(),
                acumulado, true, reacao);
        ProcessadorTransicoes.validarTotal(ativado, pais.getPopulacaoTotal());
        return ativado;
    }

    private void validarEstado(EstadoPartida estado) {
        if (estado == null || estado.getPartida() == null) {
            throw new IllegalArgumentException("EstadoPartida sem partida");
        }
        if (estado.getPaises().size() != paisesPorId.size()) {
            throw new IllegalStateException("Quantidade de países incompatível com catálogo");
        }
        Set<Integer> ids = new HashSet<>();
        for (PartidaPais p : estado.getPaises()) {
            Pais catalogo = paisesPorId.get(p.getIdPais());
            if (!ids.add(p.getIdPais()) || catalogo == null
                    || p.getIdPartida() != estado.getPartida().getId()) {
                throw new IllegalStateException("País duplicado/desconhecido ou de outra partida");
            }
            ProcessadorTransicoes.validarTotal(p, catalogo.getPopulacaoTotal());
        }
    }

    private EstadoPartida copiarEstado(EstadoPartida original, Partida partida,
                                      List<PartidaPais> paises) {
        return new EstadoPartida(partida, paises, original.getEstrategias(),
                original.getNoticias(), original.getMarcosInfluencia());
    }
}
