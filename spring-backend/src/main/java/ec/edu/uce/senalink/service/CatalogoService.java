package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.config.SenalinkProperties;
import ec.edu.uce.senalink.dto.Catalogo.AlfabetoOut;
import ec.edu.uce.senalink.dto.Catalogo.EstadoModeloOut;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionCrear;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionEditar;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionOut;
import ec.edu.uce.senalink.dto.Catalogo.LetraOut;
import ec.edu.uce.senalink.dto.Catalogo.MuestraCrear;
import ec.edu.uce.senalink.dto.Catalogo.MuestraOut;
import ec.edu.uce.senalink.dto.Catalogo.RecursoOut;
import ec.edu.uce.senalink.dto.Catalogo.ResumenOut;
import ec.edu.uce.senalink.entity.Accion;
import ec.edu.uce.senalink.entity.EstadoModelo;
import ec.edu.uce.senalink.entity.Expresion;
import ec.edu.uce.senalink.entity.LetraAlfabeto;
import ec.edu.uce.senalink.entity.MuestraEntrenamiento;
import ec.edu.uce.senalink.entity.RecursoVisual;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.repository.EstadoModeloRepository;
import ec.edu.uce.senalink.repository.ExpresionRepository;
import ec.edu.uce.senalink.repository.LetraAlfabetoRepository;
import ec.edu.uce.senalink.repository.MuestraEntrenamientoRepository;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.util.Formatos;
import ec.edu.uce.senalink.util.Reloj;
import ec.edu.uce.senalink.util.Textos;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Catálogo de expresiones, muestras de entrenamiento, alfabeto manual y estado del modelo (RF-10). */
@Service
public class CatalogoService {
    private static final List<String> LETRAS = List.of("ABCDEFGHIJKLMNÑOPQRSTUVWXYZ".split(""));
    private static final double VALOR_MAXIMO = 1000;

    private final ExpresionRepository expresiones;
    private final MuestraEntrenamientoRepository muestras;
    private final LetraAlfabetoRepository letras;
    private final EstadoModeloRepository modelo;
    private final RecursoService recursos;
    private final AuditoriaService auditoria;
    private final SenalinkProperties propiedades;

    public CatalogoService(ExpresionRepository expresiones, MuestraEntrenamientoRepository muestras,
                           LetraAlfabetoRepository letras, EstadoModeloRepository modelo, RecursoService recursos,
                           AuditoriaService auditoria, SenalinkProperties propiedades) {
        this.expresiones = expresiones;
        this.muestras = muestras;
        this.letras = letras;
        this.modelo = modelo;
        this.recursos = recursos;
        this.auditoria = auditoria;
        this.propiedades = propiedades;
    }

    // ---- expresiones
    @Transactional(readOnly = true)
    public List<ExpresionOut> listar(Boolean activa, String categoria, String q, int limite, long desplazamiento) {
        return expresiones.filtrar(activa,
                categoria == null || categoria.isEmpty() ? null : Textos.minusculas(categoria),
                q == null ? null : Textos.normalizar(q), limite, desplazamiento).stream().map(ExpresionOut::de).toList();
    }

    @Transactional(readOnly = true)
    public ExpresionOut obtener(Integer id) {
        return ExpresionOut.de(buscar(id));
    }

    @Transactional
    public ExpresionOut crear(ExpresionCrear datos, MultipartFile archivo, Actor actor) {
        expresiones.bloquearCatalogo();
        exigirCupo();
        String normalizado = Textos.normalizar(datos.texto());
        if (expresiones.findByCodigo(datos.codigo()).isPresent()) {
            throw ApiException.conflicto("Ya existe una expresión con ese código");
        }
        exigirTextoLibre(normalizado, null);

        RecursoVisual recurso = guardarRecurso(archivo, actor);
        Expresion expresion = new Expresion();
        expresion.setCodigo(datos.codigo());
        expresion.setTexto(datos.texto());
        expresion.setTextoNormalizado(normalizado);
        expresion.setCategoria(datos.categoria());
        expresion.setRecurso(recurso);
        expresion.setCreadoPorId(actor.usuarioId());
        guardar(expresion);
        modelo.marcarPendiente(Reloj.ahora());
        auditoria.registrar(evento(Accion.EXPRESION_CREADA, expresion, actor));
        return ExpresionOut.de(expresion);
    }

    @Transactional
    public ExpresionOut editar(Integer id, ExpresionEditar datos, MultipartFile archivo, Actor actor) {
        Expresion expresion = buscar(id);
        List<String> campos = new ArrayList<>();
        if (datos.texto() != null && !datos.texto().equals(expresion.getTexto())) {
            String normalizado = Textos.normalizar(datos.texto());
            exigirTextoLibre(normalizado, id);
            expresion.setTexto(datos.texto());
            expresion.setTextoNormalizado(normalizado);
            campos.add("texto");
        }
        if (datos.categoria() != null && !datos.categoria().equals(expresion.getCategoria())) {
            expresion.setCategoria(datos.categoria());
            campos.add("categoria");
        }
        if (archivo != null) {
            expresion.setRecurso(guardarRecurso(archivo, actor));
            campos.add("recurso_visual");
        }
        if (campos.isEmpty()) {
            throw ApiException.noValido("No hay cambios para guardar");
        }
        guardar(expresion);
        auditoria.registrar(evento(Accion.EXPRESION_EDITADA, expresion, actor).detalle("campos", campos));
        return ExpresionOut.de(expresion);
    }

    @Transactional
    public ExpresionOut cambiarEstado(Integer id, boolean activa, Actor actor) {
        expresiones.bloquearCatalogo();
        Expresion expresion = buscar(id);
        if (expresion.isActiva() != activa) {
            if (activa) {
                exigirCupo();
            }
            expresion.setActiva(activa);
            guardar(expresion);
            modelo.marcarPendiente(Reloj.ahora());
            auditoria.registrar(evento(Accion.EXPRESION_ESTADO, expresion, actor).detalle("activa", activa));
        }
        return ExpresionOut.de(expresion);
    }

    private Expresion buscar(Integer id) {
        return expresiones.findById(id).orElseThrow(() -> ApiException.noEncontrado("Expresión no encontrada"));
    }

    private void guardar(Expresion expresion) {
        try {
            expresiones.saveAndFlush(expresion);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflicto("Ya existe una expresión con ese código o texto");
        }
    }

    private void exigirCupo() {
        if (expresiones.countByActivaTrue() >= propiedades.maxExpresionesActivas()) {
            throw ApiException.conflicto(
                    "El catálogo ya tiene " + propiedades.maxExpresionesActivas() + " expresiones activas");
        }
    }

    private void exigirTextoLibre(String normalizado, Integer excepto) {
        if (expresiones.findByTextoNormalizado(normalizado).filter(e -> !e.getId().equals(excepto)).isPresent()) {
            throw ApiException.conflicto("Ya existe una expresión con ese texto");
        }
    }

    private RecursoVisual guardarRecurso(MultipartFile archivo, Actor actor) {
        RecursoVisual recurso = recursos.guardar(archivo, Formatos.PARA_EXPRESION, actor);
        auditoria.registrar(Evento.de(Accion.RECURSO_CARGADO).actor(actor)
                .entidad("recurso_visual", recurso.getId())
                .detalle("mime", recurso.getMimeType()).detalle("bytes", recurso.getTamanoBytes()));
        return recurso;
    }

    private static Evento evento(Accion accion, Expresion expresion, Actor actor) {
        return Evento.de(accion).actor(actor).entidad("expresion", expresion.getId())
                .detalle("codigo", expresion.getCodigo());
    }

    // ---- muestras de entrenamiento
    @Transactional
    public MuestraOut agregarMuestra(Integer expresionId, MuestraCrear datos, Actor actor) {
        revisarSecuencia(datos.secuencia());
        Expresion expresion = buscar(expresionId);
        MuestraEntrenamiento muestra = new MuestraEntrenamiento();
        muestra.setExpresionId(expresionId);
        muestra.setSecuencia(datos.secuencia());
        muestra.setNumFotogramas(datos.secuencia().size());
        muestra.setCreadoPorId(actor.usuarioId());
        muestras.save(muestra);
        modelo.marcarPendiente(Reloj.ahora());
        auditoria.registrar(Evento.de(Accion.MUESTRA_AGREGADA).actor(actor)
                .entidad("muestra_entrenamiento", muestra.getId())
                .detalle("expresion", expresion.getCodigo()).detalle("num_fotogramas", muestra.getNumFotogramas()));
        return new MuestraOut(muestra.getId(), expresionId, muestra.getNumFotogramas(), muestra.getCreadoEn());
    }

    private void revisarSecuencia(List<List<Double>> secuencia) {
        int maximo = propiedades.maxFotogramas();
        if (secuencia.isEmpty() || secuencia.size() > maximo) {
            throw ApiException.noValido("La secuencia debe tener entre 1 y " + maximo + " fotogramas");
        }
        for (int i = 0; i < secuencia.size(); i++) {
            List<Double> fotograma = secuencia.get(i);
            int valores = fotograma == null ? 0 : fotograma.size();
            if (valores != propiedades.dimVector()) {
                throw ApiException.noValido("El fotograma " + i + " tiene " + valores + " valores; se esperan "
                        + propiedades.dimVector());
            }
            for (Double valor : fotograma) {
                // La comparación negada también descarta NaN.
                if (valor == null || !(Math.abs(valor) <= VALOR_MAXIMO)) {
                    throw ApiException.noValido("El fotograma " + i + " tiene valores fuera del rango permitido");
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public List<MuestraOut> listarMuestras(Integer expresionId) {
        buscar(expresionId);
        return muestras.findByExpresionIdOrderById(expresionId).stream()
                .map(m -> new MuestraOut(m.getId(), m.getExpresionId(), m.getNumFotogramas(), m.getCreadoEn())).toList();
    }

    @Transactional
    public void eliminarMuestra(Integer id, Actor actor) {
        MuestraEntrenamiento muestra = muestras.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Muestra no encontrada"));
        muestras.delete(muestra);
        modelo.marcarPendiente(Reloj.ahora());
        auditoria.registrar(Evento.de(Accion.MUESTRA_ELIMINADA).actor(actor)
                .entidad("muestra_entrenamiento", id).detalle("expresion_id", muestra.getExpresionId()));
    }

    // ---- alfabeto manual
    @Transactional(readOnly = true)
    public AlfabetoOut alfabeto() {
        Map<String, LetraAlfabeto> guardadas = letras.findAll().stream()
                .collect(Collectors.toMap(LetraAlfabeto::getLetra, l -> l));
        List<LetraOut> todas = LETRAS.stream().map(l -> guardadas.containsKey(l)
                ? new LetraOut(l, RecursoOut.de(guardadas.get(l).getRecurso())) : new LetraOut(l, null)).toList();
        List<String> faltantes = LETRAS.stream().filter(l -> !guardadas.containsKey(l)).toList();
        return new AlfabetoOut(faltantes.isEmpty(), faltantes, todas);
    }

    @Transactional
    public LetraOut guardarLetra(String texto, MultipartFile archivo, Actor actor) {
        String letra = Textos.mayusculas(texto);
        if (!LETRAS.contains(letra)) {
            throw ApiException.noValido("La letra debe ser de la A a la Z (incluye la Ñ)");
        }
        RecursoVisual recurso = recursos.guardar(archivo, Formatos.PARA_LETRA, actor);
        LetraAlfabeto fila = letras.findById(letra).orElseGet(LetraAlfabeto::new);
        fila.setLetra(letra);
        fila.setRecurso(recurso);
        letras.save(fila);
        auditoria.registrar(Evento.de(Accion.LETRA_ACTUALIZADA).actor(actor).entidad("letra_alfabeto", letra)
                .detalle("recurso_id", recurso.getId()).detalle("mime", recurso.getMimeType()));
        return new LetraOut(letra, RecursoOut.de(recurso));
    }

    // ---- modelo y resumen
    @Transactional(readOnly = true)
    public EstadoModeloOut estadoModelo() {
        return EstadoModeloOut.de(modelo.getReferenceById(1));
    }

    @Transactional
    public EstadoModeloOut marcarEntrenado(Actor actor) {
        EstadoModelo estado = modelo.obtenerBloqueando();
        estado.setPendienteEntrenamiento(false);
        estado.setVersion(estado.getVersion() + 1);
        estado.setUltimoEntrenamiento(Reloj.ahora());
        auditoria.registrar(Evento.de(Accion.MODELO_ENTRENADO).actor(actor).entidad("estado_modelo", 1)
                .detalle("version", estado.getVersion()));
        return EstadoModeloOut.de(estado);
    }

    @Transactional(readOnly = true)
    public ResumenOut resumen() {
        long activas = expresiones.countByActivaTrue();
        Map<String, Long> porExpresion = new LinkedHashMap<>();
        expresiones.contarMuestras().forEach(c -> porExpresion.put(c.getCodigo(), c.getMuestras()));
        return new ResumenOut(activas, expresiones.count() - activas, propiedades.maxExpresionesActivas(),
                propiedades.minExpresionesActivas(), activas >= propiedades.minExpresionesActivas(), porExpresion,
                estadoModelo());
    }
}
