package com.ludopatia.game.engine;

import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Adaptador para onUpdate(tpf) do FXGL. Não contém a matemática do jogo.
 * Executa no máximo um ciclo por frame; congela frames longos no intervalo,
 * sem avalanche de ciclos após atrasos ou alternância de janelas.
 */
public final class ControladorTemporalSimulacao {
    private final MotorSimulacao motor;
    private final Supplier<EstadoPartida> estadoAtual;
    private final Consumer<ResultadoCiclo> receberResultado;
    private final double segundosPorCiclo;
    private double acumulado;
    private boolean executando;

    public ControladorTemporalSimulacao(MotorSimulacao motor,
                                       Supplier<EstadoPartida> estadoAtual,
                                       Consumer<ResultadoCiclo> receberResultado,
                                       double segundosPorCiclo) {
        this.motor = Objects.requireNonNull(motor);
        this.estadoAtual = Objects.requireNonNull(estadoAtual);
        this.receberResultado = Objects.requireNonNull(receberResultado);
        if (!Double.isFinite(segundosPorCiclo) || segundosPorCiclo <= 0) {
            throw new IllegalArgumentException("Intervalo de ciclo inválido");
        }
        this.segundosPorCiclo = segundosPorCiclo;
    }

    public void iniciar() {
        if (executando) return; // não reiniciar o contador num segundo clique
        EstadoPartida atual = Objects.requireNonNull(estadoAtual.get(), "Sem estado atual");
        if (atual.getPartida().getStatus() != StatusPartida.EM_ANDAMENTO) {
            throw new IllegalStateException("Partida não está em andamento");
        }
        executando = true;
        acumulado = 0;
    }

    public void pausar() { executando = false; }

    public void retomar() {
        EstadoPartida atual = Objects.requireNonNull(estadoAtual.get(), "Sem estado atual");
        if (atual.getPartida().getStatus() != StatusPartida.EM_ANDAMENTO) {
            throw new IllegalStateException("Partida não pode ser retomada");
        }
        executando = true;
    }

    public void encerrar() { executando = false; acumulado = 0; }

    public boolean isExecutando() { return executando; }

    public void atualizar(double tpf) {
        if (!executando) return;
        if (!Double.isFinite(tpf) || tpf < 0) throw new IllegalArgumentException("tpf inválido");
        EstadoPartida atual = estadoAtual.get();
        if (atual == null || atual.getPartida().getStatus() != StatusPartida.EM_ANDAMENTO) {
            encerrar();
            return;
        }
        acumulado += Math.min(tpf, segundosPorCiclo);
        if (acumulado < segundosPorCiclo) return;
        // Descarta qualquer excesso por frame para não enfileirar vários ciclos.
        acumulado = 0;
        ResultadoCiclo resultado = motor.executarCiclo(atual);
        // Se salvar/publicar falhar, o chamador pausa a execução. Não publicamos
        // o estado antes do callback ter confirmado persistência.
        receberResultado.accept(resultado);
        if (resultado.estadoAtualizado().getPartida().getStatus() != StatusPartida.EM_ANDAMENTO) {
            encerrar();
        }
    }
}
