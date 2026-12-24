package irisscript.codegen;

import irisscript.source.SourceSpan;

public final class SpecialGenerationException extends Exception {

    public final String code;

    public final String message;

    public final SourceSpan span;

    public SpecialGenerationException(String code, String message, SourceSpan span) {
        this.code = code;
        this.message = message;
        this.span = span;
    }

}