package ec.edu.uce.senalink.service;

import ec.edu.uce.senalink.dto.Catalogo.RecursoOut;
import ec.edu.uce.senalink.dto.Comunicacion.ElementoDeletreo;
import ec.edu.uce.senalink.dto.Comunicacion.ExpresionResueltaOut;
import ec.edu.uce.senalink.dto.Comunicacion.RespuestaVisualOut;
import ec.edu.uce.senalink.entity.Expresion;
import ec.edu.uce.senalink.entity.LetraAlfabeto;
import ec.edu.uce.senalink.error.ApiException;
import ec.edu.uce.senalink.repository.ExpresionRepository;
import ec.edu.uce.senalink.repository.LetraAlfabetoRepository;
import ec.edu.uce.senalink.util.Textos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lo que se usa durante la conversación: código a texto (RF-05) y mensaje a señas (RF-09). */
@Service
public class ComunicacionService {
    private final ExpresionRepository expresiones;
    private final LetraAlfabetoRepository letras;

    public ComunicacionService(ExpresionRepository expresiones, LetraAlfabetoRepository letras) {
        this.expresiones = expresiones;
        this.letras = letras;
    }

    /** RF-05: solo se traducen expresiones activas. */
    @Transactional(readOnly = true)
    public ExpresionResueltaOut porCodigo(String codigo) {
        return expresiones.findByCodigoAndActivaTrue(Textos.mayusculas(codigo)).map(ExpresionResueltaOut::de)
                .orElseThrow(() -> ApiException.noEncontrado("La expresión no existe o no está activa"));
    }

    /** Código y texto de cada expresión activa: las únicas que se pueden reconocer (RF-03). */
    @Transactional(readOnly = true)
    public Map<String, String> textosActivos() {
        return expresiones.findByActivaTrueOrderById().stream()
                .collect(Collectors.toMap(Expresion::getCodigo, Expresion::getTexto));
    }

    private record Coincidencia(int inicio, int fin, Expresion expresion) {
        boolean seCruza(int otroInicio, int otroFin) {
            return inicio < otroFin && otroInicio < fin;
        }
    }

    /**
     * RF-09: busca en el mensaje las expresiones del catálogo y deletrea lo que no esté en él.
     * El mensaje no se guarda: solo se usa para esta consulta.
     */
    @Transactional(readOnly = true)
    public RespuestaVisualOut respuestaVisual(String texto) {
        String mensaje = Textos.normalizar(texto);
        List<Coincidencia> coincidencias = buscarExpresiones(mensaje);

        StringBuilder resto = new StringBuilder();
        int posicion = 0;
        for (Coincidencia c : coincidencias) {
            resto.append(mensaje, posicion, c.inicio()).append(' ');
            posicion = c.fin();
        }
        String noCubierto = Textos.unirEspacios(resto.append(mensaje.substring(posicion)).toString());

        Set<String> sinRecurso = new TreeSet<>();
        List<ElementoDeletreo> deletreo = noCubierto.isEmpty() ? null : deletrear(noCubierto, sinRecurso);
        return new RespuestaVisualOut(!coincidencias.isEmpty(), noCubierto.isEmpty(),
                coincidencias.stream().map(c -> ExpresionResueltaOut.de(c.expresion())).toList(),
                noCubierto.isEmpty() ? null : noCubierto, deletreo, sinRecurso);
    }

    /** Primero las frases más largas: "me duele la cabeza" gana a "me duele". Devuelve el orden del mensaje. */
    private List<Coincidencia> buscarExpresiones(String mensaje) {
        List<Expresion> activas = new ArrayList<>(expresiones.findByActivaTrueOrderById());
        activas.sort(Comparator.comparingInt((Expresion e) -> e.getTextoNormalizado().length()).reversed());
        List<Coincidencia> encontradas = new ArrayList<>();
        for (Expresion expresion : activas) {
            Matcher m = Pattern.compile("(?<!\\S)" + Pattern.quote(expresion.getTextoNormalizado()) + "(?!\\S)")
                    .matcher(mensaje);
            while (m.find()) {
                int inicio = m.start();
                int fin = m.end();
                if (encontradas.stream().noneMatch(c -> c.seCruza(inicio, fin))) {
                    encontradas.add(new Coincidencia(inicio, fin, expresion));
                }
            }
        }
        encontradas.sort(Comparator.comparingInt(Coincidencia::inicio));
        return encontradas;
    }

    private List<ElementoDeletreo> deletrear(String texto, Set<String> sinRecurso) {
        Map<String, LetraAlfabeto> guardadas = letras.findAll().stream()
                .collect(Collectors.toMap(LetraAlfabeto::getLetra, l -> l));
        List<ElementoDeletreo> deletreo = new ArrayList<>();
        for (String caracter : texto.split("")) {
            if (caracter.equals(" ")) {
                if (!deletreo.isEmpty() && deletreo.getLast() != ElementoDeletreo.ESPACIO) {
                    deletreo.add(ElementoDeletreo.ESPACIO);
                }
                continue;
            }
            String letra = Textos.mayusculas(caracter);
            if (!letra.matches("[A-ZÑ]")) {      // los números no existen en el alfabeto manual
                continue;
            }
            LetraAlfabeto fila = guardadas.get(letra);
            if (fila == null) {
                sinRecurso.add(letra);
                deletreo.add(new ElementoDeletreo("letra", letra, null, null));
            } else {
                deletreo.add(new ElementoDeletreo("letra", letra, fila.getRecurso().getId(),
                        RecursoOut.urlDe(fila.getRecurso())));
            }
        }
        return deletreo;
    }
}
