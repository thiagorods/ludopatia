package com.ludopatia.game.view.strategies;

import java.util.*;

/**
 * Calcula a posição dos nós de uma árvore de estratégias (um grafo dirigido sem ciclos) em camadas.
 *
 * Regras: a camada de um nó é o maior caminho até uma raiz (nós sem pré-requisito ficam na camada 0);
 * dentro de cada camada a ordem reduz o cruzamento de ligações; na horizontal, cada nó fica sob a média
 * dos pais, respeitando um espaçamento mínimo. Não usa JavaFX: só números, por isso é fácil de testar.
 */
public final class LayoutArvore {

    /** Ligação "origem libera destino". */
    public record Aresta(long origem, long destino) { }

    /** Centro do nó, em pixels lógicos, com a origem no canto superior esquerdo da caixa da árvore. */
    public record Posicao(double x, double y) { }

    private final Map<Long, Posicao> posicoes = new HashMap<>();
    private double largura;
    private double altura;

    private LayoutArvore() { }

    public Posicao posicao(long id) {
        return posicoes.get(id);
    }

    /** Largura da caixa que contém todos os nós. */
    public double largura() {
        return largura;
    }

    /** Altura da caixa que contém todos os nós. */
    public double altura() {
        return altura;
    }

    /**
     * @param larguraNo largura de um nó
     * @param alturaNo  altura de um nó
     * @param espacoX   distância mínima entre os centros de dois nós da mesma camada
     * @param passoY    distância entre os centros de duas camadas consecutivas
     */
    public static LayoutArvore calcular(Collection<Long> ids, Collection<Aresta> arestas,
                                        double larguraNo, double alturaNo, double espacoX, double passoY) {
        List<Long> ordenados = new ArrayList<>(new TreeSet<>(ids));
        Set<Long> conhecidos = new HashSet<>(ordenados);

        Map<Long, List<Long>> pais = new HashMap<>();
        Map<Long, List<Long>> filhos = new HashMap<>();
        for (long id : ordenados) {
            pais.put(id, new ArrayList<>());
            filhos.put(id, new ArrayList<>());
        }
        for (Aresta a : arestas) {
            boolean valida = conhecidos.contains(a.origem()) && conhecidos.contains(a.destino())
                    && a.origem() != a.destino() && !pais.get(a.destino()).contains(a.origem());
            if (valida) {
                pais.get(a.destino()).add(a.origem());
                filhos.get(a.origem()).add(a.destino());
            }
        }

        Map<Long, Integer> profundidade = new HashMap<>();
        int maior = 0;
        for (long id : ordenados) {
            maior = Math.max(maior, profundidadeDe(id, pais, profundidade, new HashSet<>()));
        }
        List<List<Long>> camadas = new ArrayList<>();
        for (int i = 0; i <= maior; i++) {
            camadas.add(new ArrayList<>());
        }
        for (long id : ordenados) {
            camadas.get(profundidade.get(id)).add(id);
        }

        for (int volta = 0; volta < 4; volta++) {
            for (int c = 1; c < camadas.size(); c++) {
                reordenar(camadas.get(c), camadas.get(c - 1), pais);
            }
            for (int c = camadas.size() - 2; c >= 0; c--) {
                reordenar(camadas.get(c), camadas.get(c + 1), filhos);
            }
        }

        Map<Long, Double> xPorId = new HashMap<>();
        for (List<Long> camada : camadas) {
            int n = camada.size();
            double[] desejado = new double[n];
            double[] pos = new double[n];
            for (int i = 0; i < n; i++) {
                List<Long> ps = pais.get(camada.get(i));
                desejado[i] = ps.isEmpty() ? 0 : ps.stream().mapToDouble(xPorId::get).average().orElse(0);
                pos[i] = i == 0 ? desejado[0] : Math.max(desejado[i], pos[i - 1] + espacoX);
            }
            double deslocamento = media(desejado) - media(pos);       // recentraliza a camada
            for (int i = 0; i < n; i++) {
                xPorId.put(camada.get(i), pos[i] + deslocamento);
            }
        }

        double minX = xPorId.values().stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double maxX = xPorId.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double deslocaX = larguraNo / 2 - minX;

        LayoutArvore layout = new LayoutArvore();
        for (int c = 0; c < camadas.size(); c++) {
            for (long id : camadas.get(c)) {
                layout.posicoes.put(id, new Posicao(xPorId.get(id) + deslocaX, c * passoY + alturaNo / 2));
            }
        }
        layout.largura = (maxX - minX) + larguraNo;
        layout.altura = (camadas.size() - 1) * passoY + alturaNo;
        return layout;
    }

    private static int profundidadeDe(long id, Map<Long, List<Long>> pais, Map<Long, Integer> memo, Set<Long> emVisita) {
        Integer pronto = memo.get(id);
        if (pronto != null) {
            return pronto;
        }
        if (!emVisita.add(id)) {
            throw new IllegalArgumentException("Ciclo nas conexões de estratégias, envolvendo o id " + id);
        }
        int d = 0;
        for (long p : pais.get(id)) {
            d = Math.max(d, profundidadeDe(p, pais, memo, emVisita) + 1);
        }
        emVisita.remove(id);
        memo.put(id, d);
        return d;
    }

    /** Ordena a camada pela média das posições dos vizinhos na camada ao lado (empates mantêm a ordem atual). */
    private static void reordenar(List<Long> camada, List<Long> vizinha, Map<Long, List<Long>> ligacoes) {
        Map<Long, Integer> indiceVizinha = new HashMap<>();
        for (int i = 0; i < vizinha.size(); i++) {
            indiceVizinha.put(vizinha.get(i), i);
        }
        Map<Long, Double> chave = new HashMap<>();
        for (int i = 0; i < camada.size(); i++) {
            long id = camada.get(i);
            double soma = 0;
            int qtd = 0;
            for (long v : ligacoes.get(id)) {
                Integer idx = indiceVizinha.get(v);
                if (idx != null) {
                    soma += idx;
                    qtd++;
                }
            }
            chave.put(id, qtd == 0 ? i : soma / qtd);
        }
        camada.sort(Comparator.comparingDouble(chave::get));          // List.sort é estável
    }

    private static double media(double[] valores) {
        double soma = 0;
        for (double v : valores) {
            soma += v;
        }
        return valores.length == 0 ? 0 : soma / valores.length;
    }
}
