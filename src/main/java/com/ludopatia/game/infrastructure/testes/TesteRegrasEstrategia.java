package com.ludopatia.game.infrastructure.testes;

import com.ludopatia.game.infrastructure.model.entities.*;
import com.ludopatia.game.service.EstrategiaService;

import java.util.List;

/** Testa as regras de saldo e disponibilidade sem depender do banco ou de JavaFX. */
public class TesteRegrasEstrategia {
    public static void main(String[] args) {
        Estrategia opcao = new Estrategia(2, 1, "Opção de teste", "Descrição de teste",
                null, 2, 0, 0, 0, 0, 0, 0, 0);
        List<EstrategiaConexao> conexoes = List.of(new EstrategiaConexao(1, 2));
        List<PartidaEstrategia> anterior = List.of(new PartidaEstrategia(1, 1));
        Partida partida = partida(StatusPartida.EM_ANDAMENTO, 2);

        verificar(EstrategiaService.motivoBloqueio(null, opcao, List.of(), conexoes) != null,
                "Sem partida deve bloquear.");
        verificar(EstrategiaService.motivoBloqueio(partida, opcao, List.of(), conexoes) != null,
                "Sem pré-requisito deve bloquear.");
        verificar(EstrategiaService.motivoBloqueio(partida, opcao, anterior, conexoes) == null,
                "Saldo exato e pré-requisito devem permitir.");
        verificar(EstrategiaService.motivoBloqueio(partida(StatusPartida.EM_ANDAMENTO, 1),
                opcao, anterior, conexoes) != null, "Saldo insuficiente deve bloquear.");
        verificar(EstrategiaService.motivoBloqueio(partida, opcao,
                List.of(new PartidaEstrategia(1, 2)), conexoes) != null, "Duplicação deve bloquear.");
        verificar(EstrategiaService.motivoBloqueio(partida(StatusPartida.EM_FALENCIA, 5),
                opcao, anterior, conexoes) != null, "Partida encerrada deve bloquear.");
        verificar(EstrategiaService.motivoBloqueio(partida(StatusPartida.PAUSADO, 5),
                opcao, anterior, conexoes) != null, "Partida pausada deve bloquear.");
        System.out.println("7 verificações das regras de ativação passaram.");
    }

    private static Partida partida(StatusPartida status, int saldo) {
        return new Partida(1, 1, "Teste", status, 0, saldo);
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new IllegalStateException(mensagem);
    }
}
