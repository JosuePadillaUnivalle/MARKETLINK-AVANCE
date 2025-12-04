package com.marketlink.models;

import java.util.Date;
import java.util.List;

public class Pedido {
    private String id;
    private String clienteId;
    private String perfilComercialId;
    private List<PedidoItem> items;
    private Double subtotal;
    private Double total;
    private String estado;
    private String direccionEntrega;
    private Double latitudEntrega;
    private Double longitudEntrega;
    private String notas;
    private Date fechaCreacion;
    private Date fechaActualizacion;
    
    // Campos para tracking de ruta
    private String rutaGeometry; // Polyline codificado de la ruta completa
    private Double latitudRepartidor; // Última latitud del repartidor
    private Double longitudRepartidor; // Última longitud del repartidor
    private Double progresoRuta; // Progreso de la ruta (0.0 a 1.0)
    private Date fechaInicioRuta; // Cuando empezó la ruta
    private Integer duracionRutaSegundos; // Duración estimada de la ruta en segundos

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getClienteId() {
        return clienteId;
    }

    public void setClienteId(String clienteId) {
        this.clienteId = clienteId;
    }

    public String getPerfilComercialId() {
        return perfilComercialId;
    }

    public void setPerfilComercialId(String perfilComercialId) {
        this.perfilComercialId = perfilComercialId;
    }

    public List<PedidoItem> getItems() {
        return items;
    }

    public void setItems(List<PedidoItem> items) {
        this.items = items;
    }

    public Double getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(Double subtotal) {
        this.subtotal = subtotal;
    }

    public Double getTotal() {
        return total;
    }

    public void setTotal(Double total) {
        this.total = total;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getDireccionEntrega() {
        return direccionEntrega;
    }

    public void setDireccionEntrega(String direccionEntrega) {
        this.direccionEntrega = direccionEntrega;
    }

    public Double getLatitudEntrega() {
        return latitudEntrega;
    }

    public void setLatitudEntrega(Double latitudEntrega) {
        this.latitudEntrega = latitudEntrega;
    }

    public Double getLongitudEntrega() {
        return longitudEntrega;
    }

    public void setLongitudEntrega(Double longitudEntrega) {
        this.longitudEntrega = longitudEntrega;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }

    public Date getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(Date fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public Date getFechaActualizacion() {
        return fechaActualizacion;
    }

    public void setFechaActualizacion(Date fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }

    public String getRutaGeometry() {
        return rutaGeometry;
    }

    public void setRutaGeometry(String rutaGeometry) {
        this.rutaGeometry = rutaGeometry;
    }

    public Double getLatitudRepartidor() {
        return latitudRepartidor;
    }

    public void setLatitudRepartidor(Double latitudRepartidor) {
        this.latitudRepartidor = latitudRepartidor;
    }

    public Double getLongitudRepartidor() {
        return longitudRepartidor;
    }

    public void setLongitudRepartidor(Double longitudRepartidor) {
        this.longitudRepartidor = longitudRepartidor;
    }

    public Double getProgresoRuta() {
        return progresoRuta;
    }

    public void setProgresoRuta(Double progresoRuta) {
        this.progresoRuta = progresoRuta;
    }

    public Date getFechaInicioRuta() {
        return fechaInicioRuta;
    }

    public void setFechaInicioRuta(Date fechaInicioRuta) {
        this.fechaInicioRuta = fechaInicioRuta;
    }

    public Integer getDuracionRutaSegundos() {
        return duracionRutaSegundos;
    }

    public void setDuracionRutaSegundos(Integer duracionRutaSegundos) {
        this.duracionRutaSegundos = duracionRutaSegundos;
    }
}
