package ec.edu.uce.senalink.controller;

import ec.edu.uce.senalink.dto.Catalogo.AlfabetoOut;
import ec.edu.uce.senalink.dto.Catalogo.EstadoExpresionIn;
import ec.edu.uce.senalink.dto.Catalogo.EstadoModeloOut;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionCrear;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionEditar;
import ec.edu.uce.senalink.dto.Catalogo.ExpresionOut;
import ec.edu.uce.senalink.dto.Catalogo.LetraOut;
import ec.edu.uce.senalink.dto.Catalogo.MuestraCrear;
import ec.edu.uce.senalink.dto.Catalogo.MuestraOut;
import ec.edu.uce.senalink.dto.Catalogo.ResumenOut;
import ec.edu.uce.senalink.dto.Mensajes;
import ec.edu.uce.senalink.entity.RolUsuario;
import ec.edu.uce.senalink.seguridad.Actor;
import ec.edu.uce.senalink.seguridad.Roles;
import ec.edu.uce.senalink.service.CatalogoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Catálogo, muestras, modelo y alfabeto manual (RF-10), solo para el administrador. */
@RestController
@RequestMapping("/api")
@Roles(RolUsuario.ADMINISTRADOR)
public class CatalogoController {
    private final CatalogoService catalogo;

    public CatalogoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/catalogo/resumen")
    public ResumenOut resumen() {
        return catalogo.resumen();
    }

    @GetMapping("/catalogo/expresiones")
    public List<ExpresionOut> listar(
            @RequestParam(required = false) Boolean activa,
            @RequestParam(required = false) @Size(max = 50, message = Mensajes.MAXIMO) String categoria,
            @RequestParam(required = false) @Size(max = 100, message = Mensajes.MAXIMO) String q,
            @RequestParam(defaultValue = "50") @Min(value = 1, message = Mensajes.MAYOR_IGUAL)
            @Max(value = 200, message = Mensajes.MENOR_IGUAL) int limite,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = Mensajes.MAYOR_IGUAL) long desplazamiento) {
        return catalogo.listar(activa, categoria, q, limite, desplazamiento);
    }

    @GetMapping("/catalogo/expresiones/{id}")
    public ExpresionOut consultar(@PathVariable Integer id) {
        return catalogo.obtener(id);
    }

    /** Formulario multipart: codigo, texto, categoria y el archivo del recurso visual (hasta 5 MB). */
    @PostMapping("/catalogo/expresiones")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpresionOut crear(@Valid @ModelAttribute ExpresionCrear datos, @RequestParam MultipartFile archivo,
                              Actor actor) {
        return catalogo.crear(datos, archivo, actor);
    }

    @PatchMapping("/catalogo/expresiones/{id}")
    public ExpresionOut editar(@PathVariable Integer id, @Valid @ModelAttribute ExpresionEditar datos,
                               @RequestParam(required = false) MultipartFile archivo, Actor actor) {
        return catalogo.editar(id, datos, archivo, actor);
    }

    /** Las expresiones no se eliminan: se activan o desactivan. */
    @PatchMapping("/catalogo/expresiones/{id}/estado")
    public ExpresionOut cambiarEstado(@PathVariable Integer id, @Valid @RequestBody EstadoExpresionIn datos,
                                      Actor actor) {
        return catalogo.cambiarEstado(id, datos.activa(), actor);
    }

    @PostMapping("/catalogo/expresiones/{id}/muestras")
    @ResponseStatus(HttpStatus.CREATED)
    public MuestraOut agregarMuestra(@PathVariable Integer id, @Valid @RequestBody MuestraCrear datos, Actor actor) {
        return catalogo.agregarMuestra(id, datos, actor);
    }

    @GetMapping("/catalogo/expresiones/{id}/muestras")
    public List<MuestraOut> listarMuestras(@PathVariable Integer id) {
        return catalogo.listarMuestras(id);
    }

    @DeleteMapping("/catalogo/muestras/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarMuestra(@PathVariable Integer id, Actor actor) {
        catalogo.eliminarMuestra(id, actor);
    }

    @GetMapping("/modelo/estado")
    public EstadoModeloOut estadoModelo() {
        return catalogo.estadoModelo();
    }

    /** Lo llama el proceso de entrenamiento al terminar. */
    @PostMapping("/modelo/marcar-entrenado")
    public EstadoModeloOut marcarEntrenado(Actor actor) {
        return catalogo.marcarEntrenado(actor);
    }

    @GetMapping("/alfabeto")
    public AlfabetoOut alfabeto() {
        return catalogo.alfabeto();
    }

    @PutMapping("/alfabeto/{letra}")
    public LetraOut guardarLetra(@PathVariable String letra, @RequestParam MultipartFile archivo, Actor actor) {
        return catalogo.guardarLetra(letra, archivo, actor);
    }
}
