package ec.edu.uce.senalink.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Las enumeraciones se guardan con su valor en minúsculas, como las creó Alembic. */
final class Convertidores {
    private Convertidores() {
    }

    @Converter(autoApply = true)
    static class Rol implements AttributeConverter<RolUsuario, String> {
        @Override
        public String convertToDatabaseColumn(RolUsuario v) {
            return v == null ? null : v.valor();
        }

        @Override
        public RolUsuario convertToEntityAttribute(String v) {
            return v == null ? null : RolUsuario.desde(v);
        }
    }

    @Converter(autoApply = true)
    static class Tipo implements AttributeConverter<TipoRecurso, String> {
        @Override
        public String convertToDatabaseColumn(TipoRecurso v) {
            return v == null ? null : v.valor();
        }

        @Override
        public TipoRecurso convertToEntityAttribute(String v) {
            return v == null ? null : TipoRecurso.desde(v);
        }
    }
}
