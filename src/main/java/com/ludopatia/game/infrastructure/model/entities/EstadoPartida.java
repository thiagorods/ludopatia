package com.ludopatia.game.infrastructure.model.entities;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class EstadoPartida {

    private Partida partida;
    private List<PartidaPais> paises;
    private List<PartidaEstrategia> estrategias;
    private List<PartidaNoticia> noticias;
    private List<EstadoMarco> marcosInfluencia;

    // Construtor vazio
    public EstadoPartida() {
        this.paises = new ArrayList<>();
        this.estrategias = new ArrayList<>();
        this.noticias = new ArrayList<>();
        this.marcosInfluencia = new ArrayList<>();
    }

    // Construtor completo
    public EstadoPartida(
            Partida partida,
            List<PartidaPais> paises,
            List<PartidaEstrategia> estrategias,
            List<PartidaNoticia> noticias,
            List<EstadoMarco> marcosInfluencia) {

        this();

        this.partida = partida;
        setPaises(paises);
        setEstrategias(estrategias);
        setNoticias(noticias);
        setMarcosInfluencia(marcosInfluencia);
    }

    // Getters

    public Partida getPartida() {
        return partida;
    }

    public List<PartidaPais> getPaises() {
        return Collections.unmodifiableList(paises);
    }

    public List<PartidaEstrategia> getEstrategias() {
        return Collections.unmodifiableList(estrategias);
    }

    public List<PartidaNoticia> getNoticias() {
        return Collections.unmodifiableList(noticias);
    }

    public List<EstadoMarco> getMarcosInfluencia() {
        return Collections.unmodifiableList(marcosInfluencia);
    }

    // Setters

    public void setPartida(Partida partida) {
        this.partida = partida;
    }

    public void setPaises(List<PartidaPais> paises) {
        this.paises = copiarLista(paises);
    }

    public void setEstrategias(List<PartidaEstrategia> estrategias) {
        this.estrategias = copiarLista(estrategias);
    }

    public void setNoticias(List<PartidaNoticia> noticias) {
        this.noticias = copiarLista(noticias);
    }

    public void setMarcosInfluencia(List<EstadoMarco> marcosInfluencia) {
        this.marcosInfluencia = copiarLista(marcosInfluencia);
    }

    // Métodos auxiliares para gerenciamento das listas

    private <T> List<T> copiarLista(List<T> lista) {
        return lista == null ? new ArrayList<>() : new ArrayList<>(lista);
    }

    // Países

    public void adicionarPais(PartidaPais pais) {
        adicionarElemento(paises, pais);
    }

    public void removerPais(PartidaPais pais) {
        paises.remove(pais);
    }

    // Estratégias

    public void adicionarEstrategia(PartidaEstrategia estrategia) {
        adicionarElemento(estrategias, estrategia);
    }

    public void removerEstrategia(PartidaEstrategia estrategia) {
        estrategias.remove(estrategia);
    }

    // Notícias

    public void adicionarNoticia(PartidaNoticia noticia) {
        adicionarElemento(noticias, noticia);
    }

    public void removerNoticia(PartidaNoticia noticia) {
        noticias.remove(noticia);
    }

    // Marcos de influência

    public void adicionarMarcoInfluencia(EstadoMarco marco) {
        adicionarElemento(marcosInfluencia, marco);
    }

    public void removerMarcoInfluencia(EstadoMarco marco) {
        marcosInfluencia.remove(marco);
    }

    // Método genérico para inclusão de elementos
    private <T> void adicionarElemento(List<T> lista, T elemento) {
        Objects.requireNonNull(elemento, "O elemento não pode ser nulo.");

        if (!lista.contains(elemento)) {
            lista.add(elemento);
        }
    }

    // Limpeza das coleções

    public void limparPaises() {
        paises.clear();
    }

    public void limparEstrategias() {
        estrategias.clear();
    }

    public void limparNoticias() {
        noticias.clear();
    }

    public void limparMarcosInfluencia() {
        marcosInfluencia.clear();
    }

    // Limpa todos os dados associados à partida
    public void limparEstado() {
        paises.clear();
        estrategias.clear();
        noticias.clear();
        marcosInfluencia.clear();
    }

    /** Consulta por ID, sem depender da ordem da lista retornada pelo SQLite. */
    public java.util.Optional<PartidaPais> buscarPaisPorId(int idPais) {
        return paises.stream().filter(p -> p.getIdPais() == idPais).findFirst();
    }

    public long getNumExpostosAcumulado() {
        return paises.stream().mapToLong(PartidaPais::getNumExpostosAcumulado).sum();
    }

    public long getNumJogadoresEmFalencia() {
        return paises.stream().mapToLong(PartidaPais::getNumJogadoresEmFalencia).sum();
    }

    public long getNumPaisesAtivos() {
        return paises.stream().filter(PartidaPais::isAtivo).count();
    }

    // Indicadores População

    public long getNumApostadores() {
        return getNumJogadores()
                + getNumJogadoresRecorrentes()
                + getNumJogadoresEmRisco();
    }

    public long getNumJogadores() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumJogadores)
                .sum();
    }

    public long getNumJogadoresRecorrentes() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumJogadoresRecorrentes)
                .sum();
    }

    public long getNumJogadoresEmRisco() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumJogadoresEmRisco)
                .sum();
    }

    public long getNumPessoasExpostas() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumExpostos)
                .sum();
    }

    public long getNumRecuperados() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumRecuperados)
                .sum();
    }

    public long getNumNaoExpostos() {
        return paises.stream()
                .mapToLong(PartidaPais::getNumNaoExpostos)
                .sum();
    }

/*    public long getPopulacaoTotal() {
        return paises.stream()
                .mapToLong(PartidaPais::getPopulacaoTotal)
                .sum();
    }
*/
}