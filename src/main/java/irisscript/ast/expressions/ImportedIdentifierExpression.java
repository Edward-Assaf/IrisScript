package irisscript.ast.expressions;

import java.util.Objects;

import irisscript.source.SourceSpan;

public final record ImportedIdentifierExpression(String moduleUsableName, IdentifierExpression identifierExpression,
        SourceSpan span) implements Expression {

    public ImportedIdentifierExpression {
        Objects.requireNonNull(moduleUsableName, "moduleUsableName must not be null");
        Objects.requireNonNull(identifierExpression, "identifierExpression must not be null");
        Objects.requireNonNull(span, "span must not be null");
        if (moduleUsableName.isBlank()) {
            throw new IllegalArgumentException("moduleUsableName cannot be empty or blank");
        }
    }

}