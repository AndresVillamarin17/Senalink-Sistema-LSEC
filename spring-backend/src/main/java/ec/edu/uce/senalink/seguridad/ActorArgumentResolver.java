package ec.edu.uce.senalink.seguridad;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Permite que un controlador reciba el Actor como parámetro. */
public class ActorArgumentResolver implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return parametro.getParameterType() == Actor.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer contenedor,
                                  NativeWebRequest peticion, WebDataBinderFactory fabrica) {
        Object actor = peticion.getAttribute(ControlAccesoInterceptor.ATRIBUTO_ACTOR, NativeWebRequest.SCOPE_REQUEST);
        if (actor == null) {
            throw new IllegalStateException("La operación usa Actor pero está marcada como pública");
        }
        return actor;
    }
}
