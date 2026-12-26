package irisscript.ast.declarations;

import java.util.Objects;

import irisscript.source.SourceSpan;

public final record ImportDeclaration(String moduleName, String usableName, String resolvedName,
        SourceSpan span)
        implements Declaration {

    public ImportDeclaration {
        Objects.requireNonNull(moduleName, "moduleName must not be null");
        Objects.requireNonNull(usableName, "usableName must not be null");
        Objects.requireNonNull(resolvedName, "resolvedName must not be null");
        Objects.requireNonNull(span, "span must not be null");
        if (moduleName.isBlank()) {
            throw new IllegalArgumentException("moduleName cannot be empty or blank");
        }
        if (usableName.isBlank()) {
            throw new IllegalArgumentException("usableName cannot be empty or blank");
        }
    }

}