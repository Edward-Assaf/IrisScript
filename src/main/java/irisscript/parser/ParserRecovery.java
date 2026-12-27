package irisscript.parser;

import java.util.Objects;

import irisscript.diagnostics.DiagnosticCode;
import irisscript.diagnostics.DiagnosticSeverity;
import irisscript.diagnostics.DiagnosticsCollector;
import irisscript.lexer.Token;
import irisscript.lexer.TokenStream;
import irisscript.lexer.TokenType;
import irisscript.source.SourceSpan;

final class ParserRecovery {

    static final class ParseException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private ParseException() {
            super(null, null, false, false);
        }
    }

    private static final int MAX_ERRORS = 50;

    private final TokenStream tokens;

    private final DiagnosticsCollector diagnosticsCollector;

    private final boolean bracesBalanced;

    private boolean panicking;

    private int lastErrorPosition = -1;

    private int errorCount;

    ParserRecovery(TokenStream tokens, DiagnosticsCollector diagnosticsCollector) {
        this.tokens = Objects.requireNonNull(tokens, "tokens must not be null");
        this.diagnosticsCollector = Objects.requireNonNull(diagnosticsCollector,
                "diagnosticsCollector must not be null");
        this.bracesBalanced = countBraces(tokens);
    }

    // ==========================================
    // Reporting
    // ==========================================

    void report(String code, String message, SourceSpan span) {
        if (panicking || tokens.getPosition() == lastErrorPosition) {
            return;
        }
        lastErrorPosition = tokens.getPosition();
        reportAlways(code, message, span);
    }

    void reportAlways(String code, String message, SourceSpan span) {
        errorCount++;
        if (errorCount <= MAX_ERRORS) {
            emit(code, message, span);
        } else if (errorCount == MAX_ERRORS + 1) {
            emit("E1040", "Too many syntax errors; the rest are not shown", span);
        }
    }

    ParseException fail(String code, String message, SourceSpan span) {
        report(code, message, span);
        panicking = true;
        return new ParseException();
    }

    // ==========================================
    // Expecting tokens
    // ==========================================

    Token expect(TokenType expected, String code, String message) {
        if (tokens.check(expected)) {
            return tokens.consume();
        }
        // A missing ';' belongs to the line that was left unterminated.
        SourceSpan span = expected == TokenType.DELIMITER_SEMICOLON && tokens.getPosition() > 0
                ? tokens.previous().span()
                : tokens.peek().span();
        // One stray token sits in front of the expected one: drop it.
        if (isCloser(expected) && isCloser(tokens.peek().type()) && tokens.peek(1).type() == expected) {
            report("E1039", "Unexpected token '" + tokens.peek().lexeme() + "'", tokens.peek().span());
            tokens.consume();
            return tokens.consume();
        }
        // The token was simply left out: carry on as if it were there.
        if (canAssume(expected, tokens.peek().type())) {
            report(code, message, span);
            return tokens.previous();
        }
        throw fail(code, message, span);
    }

    private static boolean isCloser(TokenType type) {
        return type == TokenType.DELIMITER_SEMICOLON || type == TokenType.DELIMITER_RPAREN
                || type == TokenType.DELIMITER_RBRACKET;
    }

    private boolean canAssume(TokenType expected, TokenType next) {
        if (tokens.getPosition() == 0) {
            return false;
        }
        return switch (expected) {
            case DELIMITER_SEMICOLON -> next == TokenType.DELIMITER_RBRACE || next == TokenType.EOF
                    || next == TokenType.IDENTIFIER || next == TokenType.OPERATOR_TWO_PLUS
                    || next == TokenType.OPERATOR_TWO_MINUS || next == TokenType.KEYWORD_WHEN
                    || next == TokenType.KEYWORD_OTHERWISE || startsStatement(next) || startsTopLevel(next);
            case DELIMITER_RPAREN -> next == TokenType.DELIMITER_LBRACE || next == TokenType.DELIMITER_SEMICOLON;
            case DELIMITER_RBRACKET -> next == TokenType.DELIMITER_SEMICOLON || next == TokenType.OPERATOR_ONE_EQ
                    || next == TokenType.DELIMITER_RPAREN;
            default -> false;
        };
    }

    // ==========================================
    // Synchronisation
    // ==========================================

    void synchronize(int start, boolean inBlock) {
        int braces = Math.max(0, depth(start, TokenType.DELIMITER_LBRACE, TokenType.DELIMITER_RBRACE));
        int parens = Math.max(0, depth(start, TokenType.DELIMITER_LPAREN, TokenType.DELIMITER_RPAREN));
        boolean moved = tokens.getPosition() > start;
        // The failure may have happened just after the statement had ended.
        if (moved && braces == 0 && parens == 0 && isTerminator(tokens.previous().type())) {
            panicking = false;
            return;
        }
        while (!tokens.isAtEnd()) {
            TokenType type = tokens.peek().type();
            if (startsTopLevel(type) && moved) {
                break;
            }
            if (braces == 0) {
                if (type == TokenType.DELIMITER_RBRACE) {
                    if (!inBlock) {
                        tokens.consume(); // belongs to the broken code
                    }
                    break;
                }
                if (parens == 0 && moved && startsStatement(type) && type != TokenType.DELIMITER_LBRACE) {
                    break;
                }
            }
            tokens.consume();
            moved = true;
            if (type == TokenType.DELIMITER_LBRACE || type == TokenType.DELIMITER_DOLLAR_LBRACE) {
                braces++;
                parens = 0;
            } else if (type == TokenType.DELIMITER_RBRACE) {
                braces--;
                if (braces == 0 && !tokens.check(TokenType.KEYWORD_ELSE) && !tokens.check(TokenType.KEYWORD_ELSEIF)) {
                    tokens.match(TokenType.DELIMITER_SEMICOLON);
                    break;
                }
            } else if (type == TokenType.DELIMITER_LPAREN) {
                parens++;
            } else if (type == TokenType.DELIMITER_RPAREN) {
                parens = Math.max(0, parens - 1);
            } else if (type == TokenType.DELIMITER_SEMICOLON && braces == 0 && parens == 0) {
                break;
            }
        }
        panicking = false;
    }

    boolean skipToBlock() {
        int start = tokens.getPosition();
        int parens = 0;
        while (!tokens.isAtEnd()) {
            TokenType type = tokens.peek().type();
            if (type == TokenType.DELIMITER_LBRACE) {
                panicking = false;
                return true;
            }
            if (type == TokenType.DELIMITER_RBRACE || startsTopLevel(type)
                    || (type == TokenType.DELIMITER_SEMICOLON && parens <= 0)) {
                break;
            }
            if (type == TokenType.DELIMITER_LPAREN) {
                parens++;
            } else if (type == TokenType.DELIMITER_RPAREN) {
                parens--;
            }
            tokens.consume();
        }
        tokens.seek(start);
        return false;
    }

    void synchronizeSwitchBranch(int start) {
        int braces = Math.max(0, depth(start, TokenType.DELIMITER_LBRACE, TokenType.DELIMITER_RBRACE));
        while (!tokens.isAtEnd()) {
            TokenType type = tokens.peek().type();
            if (braces == 0 && tokens.getPosition() > start && (type == TokenType.KEYWORD_WHEN
                    || type == TokenType.KEYWORD_OTHERWISE || type == TokenType.DELIMITER_RBRACE)) {
                break;
            }
            if (startsTopLevel(type)) {
                break;
            }
            if (type == TokenType.DELIMITER_LBRACE || type == TokenType.DELIMITER_DOLLAR_LBRACE) {
                braces++;
            } else if (type == TokenType.DELIMITER_RBRACE) {
                braces--;
            }
            tokens.consume();
        }
        panicking = false;
    }

    boolean blockWasLeftOpen() {
        return !bracesBalanced && startsTopLevel(tokens.peek().type());
    }

    // ==========================================
    // Helpers
    // ==========================================

    private void emit(String code, String message, SourceSpan span) {
        diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode(code), message, span);
    }

    private int depth(int start, TokenType open, TokenType close) {
        int current = tokens.getPosition();
        int depth = 0;
        tokens.seek(start);
        while (tokens.getPosition() < current && !tokens.isAtEnd()) {
            TokenType type = tokens.consume().type();
            if (type == open || (open == TokenType.DELIMITER_LBRACE && type == TokenType.DELIMITER_DOLLAR_LBRACE)) {
                depth++;
            } else if (type == close) {
                depth--;
            }
        }
        tokens.seek(current);
        return depth;
    }

    private static boolean countBraces(TokenStream tokens) {
        int balance = 0;
        for (int i = 0; i < tokens.size(); i++) {
            TokenType type = tokens.peek(i - tokens.getPosition()).type();
            if (type == TokenType.DELIMITER_LBRACE || type == TokenType.DELIMITER_DOLLAR_LBRACE) {
                balance++;
            } else if (type == TokenType.DELIMITER_RBRACE) {
                balance--;
            }
        }
        return balance <= 0;
    }

    private static boolean isTerminator(TokenType type) {
        return type == TokenType.DELIMITER_SEMICOLON || type == TokenType.DELIMITER_RBRACE;
    }

    static boolean startsTopLevel(TokenType type) {
        return switch (type) {
            case KEYWORD_FUNCTION, KEYWORD_IMPORT, KEYWORD_GLOBAL, KEYWORD_NOEXPORT -> true;
            default -> false;
        };
    }

    private static boolean startsStatement(TokenType type) {
        return switch (type) {
            case KEYWORD_VARIABLE, KEYWORD_CONSTANT, KEYWORD_IF, KEYWORD_WHILE, KEYWORD_FOR, KEYWORD_FOREACH,
                    KEYWORD_SWITCH, KEYWORD_RETURN, KEYWORD_BREAK, KEYWORD_SKIP, KEYWORD_TERMINAL,
                    KEYWORD_NATIVE_RETURN, DELIMITER_LBRACE ->
                true;
            default -> false;
        };
    }

}