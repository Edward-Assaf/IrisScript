package irisscript.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import irisscript.build.DependenciesResolver;
import irisscript.ast.CompilationUnit;
import irisscript.ast.declarations.*;
import irisscript.ast.expressions.*;
import irisscript.ast.statements.*;
import irisscript.ast.types.TypeNode;
import irisscript.diagnostics.DiagnosticsCollector;
import irisscript.lexer.Token;
import irisscript.lexer.TokenStream;
import irisscript.lexer.TokenType;
import irisscript.parser.ParserRecovery.ParseException;
import irisscript.source.SourceSpan;

public final class IrisParser {

    private final DiagnosticsCollector diagnosticsCollector;

    private TokenStream tokens;

    public IrisParser(DiagnosticsCollector diagnosticsCollector) {
        this.diagnosticsCollector = Objects.requireNonNull(diagnosticsCollector,
                "diagnosticsCollector must not be null");
    }

    private String currentFileName;

    private ParserRecovery recovery;

    public CompilationUnit parse(TokenStream tokens, String sourceFileName) {
        this.tokens = Objects.requireNonNull(tokens, "tokens must not be null");
        this.currentFileName = sourceFileName;
        this.recovery = new ParserRecovery(tokens, diagnosticsCollector);
        List<Declaration> declarations = new ArrayList<>();
        List<Statement> statements = new ArrayList<>();
        Token firstToken = tokens.peek();
        while (!this.tokens.isAtEnd()) {
            int startIndex = this.tokens.getPosition();
            Token startToken = this.tokens.peek();
            boolean isDeclaration = isDeclaration(startToken);
            try {
                if (this.tokens.check(TokenType.DELIMITER_RBRACE)) {
                    recovery.report("E1035", "Unmatched '}'", this.tokens.peek().span());
                    this.tokens.consume();
                    continue;
                }
                if (this.tokens.match(TokenType.KEYWORD_GLOBAL)) {
                    Token globalToken = this.tokens.previous();
                    if (this.tokens.check(TokenType.KEYWORD_FUNCTION)) {
                        declarations.add(parseFunctionDeclaration(true, false, globalToken));
                    } else if (this.tokens.match(TokenType.KEYWORD_VARIABLE, TokenType.KEYWORD_CONSTANT)) {
                        boolean isConstant = this.tokens.previous().type() == TokenType.KEYWORD_CONSTANT;
                        statements.addAll(parseVariableOrConstantDeclaration(this.tokens.previous(), isConstant,
                                true, false, globalToken));
                    } else {
                        throw recovery.fail("E1012", "Expected function or variable declaration after 'global'",
                                this.tokens.peek().span());
                    }
                } else if (this.tokens.match(TokenType.KEYWORD_NOEXPORT)) {
                    Token exportToken = this.tokens.previous();
                    if (this.tokens.check(TokenType.KEYWORD_FUNCTION)) {
                        declarations.add(parseFunctionDeclaration(false, true, exportToken));
                    } else if (this.tokens.match(TokenType.KEYWORD_VARIABLE, TokenType.KEYWORD_CONSTANT)) {
                        boolean isConstant = this.tokens.previous().type() == TokenType.KEYWORD_CONSTANT;
                        statements.addAll(parseVariableOrConstantDeclaration(this.tokens.previous(), isConstant,
                                false, true, exportToken));
                    } else {
                        throw recovery.fail("E1032", "Expected function or variable declaration after 'noexport'",
                                this.tokens.peek().span());
                    }
                } else if (this.tokens.check(TokenType.KEYWORD_FUNCTION)) {
                    declarations.add(parseFunctionDeclaration(false, false, this.tokens.peek()));
                } else if (this.tokens.check(TokenType.KEYWORD_IMPORT)) {
                    declarations.add(parseImportDeclaration());
                } else {
                    statements.addAll(parseStatement());
                }
            } catch (ParseException e) {
                SourceSpan errorSpan = spanFrom(startToken, lastConsumedOr(startToken, startIndex));
                if (isDeclaration) {
                    declarations.add(new ErrorDeclaration(errorSpan));
                } else {
                    statements.add(new ErrorStatement(errorSpan));
                }
                recovery.synchronize(startIndex, false);
            }
            if (this.tokens.getPosition() == startIndex && !this.tokens.isAtEnd()) {
                this.tokens.consume();
            }
        }
        Token lastToken = this.tokens.peek();
        SourceSpan unitSpan = spanFrom(firstToken, lastToken);
        return new CompilationUnit(declarations, statements, unitSpan, sourceFileName);
    }

    // ==========================================
    // Declarations
    // ==========================================

    private Declaration parseFunctionDeclaration(boolean isGlobal, boolean noexport, Token declarationStart) {
        tokens.consume(); // 'function'
        Token nameToken;
        TypeNode returnType;
        List<ParameterDeclaration> parameters = new ArrayList<>();
        try {
            nameToken = consume(TokenType.IDENTIFIER, "E1009", "Expected function name");
            returnType = parseType();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after function return type");
            if (!tokens.check(TokenType.DELIMITER_RPAREN)) {
                boolean defaultParameterFound = false;
                do {
                    if (!tokens.match(TokenType.KEYWORD_VARIABLE, TokenType.KEYWORD_CONSTANT)) {
                        throw recovery.fail("E1011", "Expected 'variable' or 'constant' keyword", tokens.peek().span());
                    }
                    Token keyword = tokens.previous();
                    boolean isConstant = keyword.type() == TokenType.KEYWORD_CONSTANT;
                    Token paramName = consume(TokenType.IDENTIFIER, "E1009", "Expected parameter name");
                    TypeNode paramType = parseType();
                    Expression defaultVal = null;
                    if (tokens.match(TokenType.OPERATOR_ONE_EQ)) {
                        defaultVal = parseExpression();
                        defaultParameterFound = true;
                    } else if (defaultParameterFound) {
                        recovery.reportAlways("E1029",
                                "A parameter with no default value cannot appear after a parameter with a default value",
                                SourceSpan.covering(keyword.span(), paramType.span()));
                    }
                    SourceSpan paramSpan;
                    if (defaultVal == null) {
                        paramSpan = SourceSpan.covering(keyword.span(), paramType.span());
                    } else {
                        paramSpan = SourceSpan.covering(keyword.span(), defaultVal.span());
                    }
                    parameters.add(new ParameterDeclaration(paramName.lexeme(), paramType, isConstant,
                            defaultVal, paramSpan));
                } while (tokens.match(TokenType.DELIMITER_COMMA));
            }
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after parameters");
        } catch (ParseException e) {
            if (!recovery.skipToBlock()) {
                throw e;
            }
            BlockStatement body = parseBlockStatement(); // still check the body
            return new ErrorDeclaration(SourceSpan.covering(declarationStart.span(), body.span()));
        }
        BlockStatement body = parseBlockStatement();
        SourceSpan span = SourceSpan.covering(declarationStart.span(), body.span());
        return new FunctionDeclaration(nameToken.lexeme(), parameters, returnType, body, span, isGlobal, noexport);
    }

    private ImportDeclaration parseImportDeclaration() {
        Token importToken = tokens.consume();
        Token module = consume(TokenType.LITERAL_TEXT, "E1030",
                "Expected module-file-name text literal after 'import'");
        consume(TokenType.KEYWORD_AS, "E1031", "Expected 'as' clause after module-file-name text literal");
        Token identifier = consume(TokenType.IDENTIFIER, "E1009", "Expected identifier name for imported file");
        Token semi = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after module identifier");
        String moduleName = module.literal().toString();
        return new ImportDeclaration(moduleName, identifier.lexeme().toString(),
                DependenciesResolver.resolveModuleName(moduleName, currentFileName), spanFrom(importToken, semi));
    }

    // ==========================================
    // Statements
    // ==========================================

    private List<Statement> parseStatement() {
        if (tokens.check(TokenType.KEYWORD_ELSE) || tokens.check(TokenType.KEYWORD_ELSEIF)) {
            Token elseToken = tokens.consume();
            throw recovery.fail("E1037", "'" + elseToken.lexeme() + "' is without a matching 'if'", elseToken.span());
        }
        if (tokens.match(TokenType.KEYWORD_GLOBAL)) {
            Token globalToken = tokens.previous();
            throw recovery.fail("E1013", "'global' declarations are only allowed at the top level", globalToken.span());
        }
        if (tokens.match(TokenType.KEYWORD_IMPORT)) {
            Token importToken = tokens.previous();
            throw recovery.fail("E1033", "'import' declarations are only allowed at the top level", importToken.span());
        }
        if (tokens.match(TokenType.KEYWORD_NOEXPORT)) {
            Token noexportToken = tokens.previous();
            throw recovery.fail("E1034", "'noexport' declarations are only allowed at the top level",
                    noexportToken.span());
        }
        if (tokens.match(TokenType.KEYWORD_VARIABLE)) {
            return parseVariableOrConstantDeclaration(tokens.previous(), false, false, false, tokens.previous());
        }
        if (tokens.match(TokenType.KEYWORD_CONSTANT)) {
            return parseVariableOrConstantDeclaration(tokens.previous(), true, false, false, tokens.previous());
        }
        if (tokens.check(TokenType.KEYWORD_IF)) {
            return List.of(parseIfStatement());
        }
        if (tokens.check(TokenType.KEYWORD_WHILE)) {
            return List.of(parseWhileStatement());
        }
        if (tokens.check(TokenType.KEYWORD_FOR)) {
            return List.of(parseForStatement());
        }
        if (tokens.check(TokenType.KEYWORD_FOREACH)) {
            return List.of(parseForeachStatement());
        }
        if (tokens.check(TokenType.KEYWORD_SWITCH)) {
            return List.of(parseSwitchStatement());
        }
        if (tokens.match(TokenType.KEYWORD_RETURN)) {
            return List.of(parseReturnStatement(tokens.previous()));
        }
        if (tokens.match(TokenType.KEYWORD_BREAK)) {
            return List.of(parseBreakStatement(tokens.previous()));
        }
        if (tokens.match(TokenType.KEYWORD_SKIP)) {
            return List.of(parseSkipStatement(tokens.previous()));
        }
        if (tokens.match(TokenType.KEYWORD_TERMINAL)) {
            return List.of(parseTerminalStatement(tokens.previous()));
        }
        if (tokens.match(TokenType.KEYWORD_NATIVE_RETURN)) {
            return List.of(parseNativeReturnStatement(tokens.previous()));
        }
        if (tokens.check(TokenType.DELIMITER_LBRACE)) {
            return List.of(parseBlockStatement());
        }
        return List.of(parseExpressionStatement());
    }

    private List<Statement> parseVariableOrConstantDeclaration(Token keywordToken, boolean isConstant,
            boolean isGlobal, boolean noexport, Token declarationStart) {
        List<Token> nameTokens = new ArrayList<>();
        nameTokens.add(consume(TokenType.IDENTIFIER, "E1009", "Expected variable name"));
        while (tokens.match(TokenType.DELIMITER_COMMA)) {
            nameTokens.add(consume(TokenType.IDENTIFIER, "E1009", "Expected variable name after ','"));
        }
        TypeNode type = parseType();
        List<Expression> initializers = new ArrayList<>();
        if (tokens.match(TokenType.OPERATOR_ONE_EQ)) {
            initializers.add(parseExpression());
            while (tokens.match(TokenType.DELIMITER_COMMA)) {
                initializers.add(parseExpression());
            }
            if (initializers.size() != nameTokens.size()) {
                recovery.reportAlways("E1025", "Number of initializers (" + initializers.size()
                        + ") does not match number of variables (" + nameTokens.size() + ")",
                        tokens.previous().span());
            }
        } else if (isConstant) {
            for (Token name : nameTokens) {
                recovery.reportAlways("E1010", "Constant '" + name.lexeme() + "' must be initialized", name.span());
            }
        }
        Token semicolon = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after variable declaration");
        SourceSpan span = SourceSpan.covering(declarationStart.span(), semicolon.span());
        List<Statement> result = new ArrayList<>();
        for (int i = 0; i < nameTokens.size(); i++) {
            Expression initializer = i >= initializers.size() ? null : initializers.get(i);
            result.add(new VariableDeclarationStatement(nameTokens.get(i).lexeme(), type, initializer, isConstant, span,
                    isGlobal, noexport));
        }
        return result;
    }

    private Statement parseElseBranch() {
        if (tokens.check(TokenType.KEYWORD_IF)) {
            recovery.reportAlways("E1038", "Use 'elseif' instead of 'else if'", tokens.peek().span());
            return parseIfStatement();
        }
        return parseBlockStatement();
    }

    private IfStatement parseIfStatement() {
        Token ifKeyword = tokens.consume(); // 'if'
        Expression condition;
        try {
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'if'");
            condition = parseExpression();
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after if condition");
        } catch (ParseException e) {
            if (!recovery.skipToBlock()) {
                throw e;
            }
            condition = new ErrorExpression(ifKeyword.span());
        }
        BlockStatement thenBranch = parseBlockStatement();
        Statement elseBranch = null;
        if (tokens.match(TokenType.KEYWORD_ELSEIF)) {
            elseBranch = parseElseIf(tokens.previous());
        } else if (tokens.match(TokenType.KEYWORD_ELSE)) {
            elseBranch = parseElseBranch();
        }
        SourceSpan span = SourceSpan.covering(ifKeyword.span(),
                elseBranch != null ? elseBranch.span() : thenBranch.span());
        return new IfStatement(condition, thenBranch, elseBranch, span);
    }

    private IfStatement parseElseIf(Token elseIfKeyword) {
        Expression condition;
        try {
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'elseif'");
            condition = parseExpression();
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after elseif condition");
        } catch (ParseException e) {
            if (!recovery.skipToBlock()) {
                throw e;
            }
            condition = new ErrorExpression(elseIfKeyword.span());
        }
        BlockStatement thenBranch = parseBlockStatement();
        Statement elseBranch = null;
        if (tokens.match(TokenType.KEYWORD_ELSEIF)) {
            elseBranch = parseElseIf(tokens.previous());
        } else if (tokens.match(TokenType.KEYWORD_ELSE)) {
            elseBranch = parseElseBranch();
        }
        SourceSpan span = SourceSpan.covering(elseIfKeyword.span(),
                elseBranch != null ? elseBranch.span() : thenBranch.span());
        return new IfStatement(condition, thenBranch, elseBranch, span);
    }

    private WhileStatement parseWhileStatement() {
        Token whileKeyword = tokens.consume(); // 'while'
        Expression condition;
        try {
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'while'");
            condition = parseExpression();
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after while condition");
        } catch (ParseException e) {
            if (!recovery.skipToBlock()) {
                throw e;
            }
            condition = new ErrorExpression(whileKeyword.span());
        }
        BlockStatement body = parseBlockStatement();
        SourceSpan span = SourceSpan.covering(whileKeyword.span(), body.span());
        return new WhileStatement(condition, body, span);
    }

    private ForStatement parseForStatement() {
        Token forKeyword = tokens.consume(); // 'for'
        consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'for'");
        List<Statement> initializations = new ArrayList<>();
        if (tokens.match(TokenType.KEYWORD_VARIABLE, TokenType.KEYWORD_CONSTANT)) {
            Token variableStart = tokens.previous();
            boolean isConstant = (variableStart.type() == TokenType.KEYWORD_CONSTANT);
            initializations = parseVariableOrConstantDeclaration(variableStart, isConstant, false, false,
                    variableStart);
        } else if (!tokens.check(TokenType.DELIMITER_SEMICOLON)) {
            do {
                Expression expression = parseExpression();
                initializations.add(new ExpressionStatement(expression, expression.span()));
            } while (tokens.match(TokenType.DELIMITER_COMMA));
            consume(TokenType.DELIMITER_SEMICOLON, "E1027",
                    "Either missing ';' or an illegal kind of statement in 'for' initializations was used");
        } else {
            tokens.consume(); // ';'
        }
        Expression condition = null;
        if (!tokens.check(TokenType.DELIMITER_SEMICOLON)) {
            condition = parseExpression();
            consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after 'for' condition");
        } else {
            tokens.consume(); // ';'
        }
        List<Expression> updates = new ArrayList<>();
        if (!tokens.check(TokenType.DELIMITER_RPAREN)) {
            do {
                updates.add(parseExpression());
            } while (tokens.match(TokenType.DELIMITER_COMMA));
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after 'for' updates");
        } else {
            tokens.consume(); // ')'
        }
        BlockStatement body = parseBlockStatement();
        SourceSpan span = SourceSpan.covering(forKeyword.span(), body.span());
        return new ForStatement(initializations, condition, updates, body, span);
    }

    private ForEachStatement parseForeachStatement() {
        Token foreachKeyword = tokens.consume(); // 'foreach'
        consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'foreach'");
        if (!tokens.match(TokenType.KEYWORD_VARIABLE, TokenType.KEYWORD_CONSTANT)) {
            throw recovery.fail("E1011", "Expected 'variable' or 'constant' keyword", tokens.peek().span());
        }
        Token variableStart = tokens.previous();
        boolean isConstant = (variableStart.type() == TokenType.KEYWORD_CONSTANT);
        Token variableName = consume(TokenType.IDENTIFIER, "E1009", "Expected variable name");
        consume(TokenType.DELIMITER_COLON, "E1028", "Expected ':' after variable declaration in 'foreach'");
        Expression iterable = parseExpression();
        consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after 'foreach' iterable");
        BlockStatement body = parseBlockStatement();
        VariableDeclarationStatement variable = new VariableDeclarationStatement(variableName.lexeme(), null, null,
                isConstant, spanFrom(variableStart, variableName), false, false);
        SourceSpan span = SourceSpan.covering(foreachKeyword.span(), body.span());
        return new ForEachStatement(variable, iterable, body, span);
    }

    private SwitchStatement parseSwitchStatement() {
        Token switchKeyword = tokens.consume(); // 'switch'
        consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'switch'");
        Expression target = parseExpression();
        consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after switch target");
        consume(TokenType.DELIMITER_LBRACE, "E1007", "Expected '{' for 'switch' statement'");
        List<Expression> caseValues = new ArrayList<>();
        List<BlockStatement> caseStatements = new ArrayList<>();
        BlockStatement defaultCase = null;
        while (!tokens.check(TokenType.DELIMITER_RBRACE) && !tokens.isAtEnd()) {
            int branchStart = tokens.getPosition();
            try {
                if (tokens.match(TokenType.KEYWORD_WHEN)) {
                    Expression caseValue = parseExpression();
                    BlockStatement caseBlock = parseBlockStatement();
                    caseValues.add(caseValue);
                    caseStatements.add(caseBlock);
                } else if (tokens.match(TokenType.KEYWORD_OTHERWISE)) {
                    Token otherwiseToken = tokens.previous();
                    BlockStatement defaultBlock = parseBlockStatement();
                    if (defaultCase != null) {
                        recovery.reportAlways("E1019",
                                "A default 'otherwise' branch already exists in this 'switch' statement",
                                otherwiseToken.span());
                    } else {
                        defaultCase = defaultBlock;
                    }
                } else {
                    Token unknown = tokens.consume();
                    throw recovery.fail("E1020", "Expected 'when' or 'otherwise', found '" + unknown.lexeme() + "'",
                            unknown.span());
                }
            } catch (ParseException e) {
                recovery.synchronizeSwitchBranch(branchStart);
            }
        }
        Token closingBrace = consume(TokenType.DELIMITER_RBRACE, "E1006", "Expected '}' after 'switch' statement");
        SourceSpan span = spanFrom(switchKeyword, closingBrace);
        return new SwitchStatement(target, caseValues, caseStatements, defaultCase, span);
    }

    private ReturnStatement parseReturnStatement(Token returnToken) {
        Expression value = null;
        if (!tokens.check(TokenType.DELIMITER_SEMICOLON)) {
            value = parseExpression();
        }
        Token semi = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after return statement");
        return new ReturnStatement(value, spanFrom(returnToken, semi));
    }

    private BreakStatement parseBreakStatement(Token breakToken) {
        Token semi = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after 'break'");
        return new BreakStatement(spanFrom(breakToken, semi));
    }

    private SkipStatement parseSkipStatement(Token skipToken) {
        Token semi = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after 'skip'");
        return new SkipStatement(spanFrom(skipToken, semi));
    }

    private TerminalStatement parseTerminalStatement(Token terminalToken) {
        Expression expression = parseExpression();
        Token semiColon = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after expression");
        SourceSpan span = spanFrom(terminalToken, semiColon);
        return new TerminalStatement(expression, span);
    }

    private NativeReturnStatement parseNativeReturnStatement(Token nativeToken) {
        Expression expression = parseExpression();
        Token semiColon = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after expression");
        SourceSpan span = spanFrom(nativeToken, semiColon);
        return new NativeReturnStatement(expression, span);
    }

    private BlockStatement parseBlockStatement() {
        Token openBrace = consume(TokenType.DELIMITER_LBRACE, "E1007", "Expected '{'");
        List<Statement> statements = new ArrayList<>();
        while (!tokens.check(TokenType.DELIMITER_RBRACE) && !tokens.isAtEnd()) {
            int startIndex = tokens.getPosition();
            Token startToken = tokens.peek();
            if (recovery.blockWasLeftOpen()) {
                recovery.report("E1006", "Missing '}' before '" + startToken.lexeme() + "'", startToken.span());
                return new BlockStatement(statements, spanFrom(openBrace, tokens.previous()));
            }
            try {
                if (tokens.check(TokenType.KEYWORD_FUNCTION)) {
                    recovery.reportAlways("E1036", "Functions cannot be declared inside a block",
                            startToken.span());
                    parseFunctionDeclaration(false, false, startToken); // consumed and discarded
                    continue;
                }
                statements.addAll(parseStatement());
            } catch (ParseException e) {
                SourceSpan errorSpan = spanFrom(startToken, lastConsumedOr(startToken, startIndex));
                statements.add(new ErrorStatement(errorSpan));
                recovery.synchronize(startIndex, true);
            }
            if (tokens.getPosition() == startIndex && !tokens.isAtEnd()
                    && !tokens.check(TokenType.DELIMITER_RBRACE)) {
                tokens.consume();
            }
        }
        Token closeBrace = consume(TokenType.DELIMITER_RBRACE, "E1006", "Expected '}' after block");
        return new BlockStatement(statements, spanFrom(openBrace, closeBrace));
    }

    private ExpressionStatement parseExpressionStatement() {
        Expression expr = parseExpression();
        Token semi = consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after expression");
        return new ExpressionStatement(expr, SourceSpan.covering(expr.span(), semi.span()));
    }

    // ==========================================
    // Expressions
    // ==========================================

    private Expression parseExpression() {
        return parseAssignment();
    }

    private Expression parseAssignment() {
        Expression expr = parseTernary();
        AssignmentOperator operator = null;
        if (tokens.match(TokenType.OPERATOR_ONE_EQ)) {
            operator = AssignmentOperator.ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_PLUS_EQ)) {
            operator = AssignmentOperator.ADD_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_MINUS_EQ)) {
            operator = AssignmentOperator.SUBTRACT_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_STAR_EQ)) {
            operator = AssignmentOperator.MULTIPLY_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_SLASH_EQ)) {
            operator = AssignmentOperator.DIVIDE_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_PERCENT_EQ)) {
            operator = AssignmentOperator.MODULO_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_AMPERSAND_EQ)) {
            operator = AssignmentOperator.BITWISE_AND_ASSIGN;
        } else if (tokens.match(TokenType.OPERATOR_PIPE_EQ)) {
            operator = AssignmentOperator.BITWISE_OR_ASSIGN;
        }
        if (operator != null) {
            Token assignToken = tokens.previous();
            Expression value = parseAssignment();
            if (isAssignable(expr)) {
                SourceSpan span = SourceSpan.covering(expr.span(), value.span());
                return new AssignmentExpression(expr, value, operator, span);
            }
            recovery.reportAlways("E1004",
                    "Invalid assignment target, only identifiers and index targets are permitted",
                    assignToken.span());
            return new ErrorExpression(SourceSpan.covering(expr.span(), value.span()));
        }
        return expr;
    }

    private Expression parseTernary() {
        if (tokens.match(TokenType.OPERATOR_QUESTION)) {
            Token questionToken = tokens.previous();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' before ternary condition");
            Expression condition = parseExpression();
            consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after ternary condition");
            consume(TokenType.DELIMITER_ARROW, "E1017", "Expected '->' after ternary condition");
            Expression ifTrue = parseExpression();
            consume(TokenType.DELIMITER_COLON, "E1018", "Expected ':' between ternary branches");
            Expression ifFalse = parseExpression();
            SourceSpan span = SourceSpan.covering(questionToken.span(), ifFalse.span());
            return new TernaryExpression(condition, ifTrue, ifFalse, span);
        }
        return parseLogicalOr();
    }

    private Expression parseLogicalOr() {
        Expression left = parseLogicalAnd();
        while (tokens.match(TokenType.OPERATOR_TWO_PIPE)) {
            Expression right = parseLogicalAnd();
            left = new BinaryExpression(left, BinaryOperator.OR, right,
                    SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseLogicalAnd() {
        Expression left = parseBitwiseOr();
        while (tokens.match(TokenType.OPERATOR_TWO_AMPERSAND)) {
            Expression right = parseBitwiseOr();
            left = new BinaryExpression(left, BinaryOperator.AND, right,
                    SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseBitwiseOr() {
        Expression left = parseBitwiseAnd();
        while (tokens.match(TokenType.OPERATOR_PIPE)) {
            Expression right = parseBitwiseAnd();
            left = new BinaryExpression(left, BinaryOperator.BITWISE_OR, right,
                    SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseBitwiseAnd() {
        Expression left = parseEquality();
        while (tokens.match(TokenType.OPERATOR_AMPERSAND)) {
            Expression right = parseEquality();
            left = new BinaryExpression(left, BinaryOperator.BITWISE_AND, right,
                    SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseEquality() {
        Expression left = parseRelational();
        while (true) {
            if (tokens.match(TokenType.OPERATOR_TWO_EQ)) {
                Expression right = parseRelational();
                left = new BinaryExpression(left, BinaryOperator.EQUAL, right,
                        SourceSpan.covering(left.span(), right.span()));
            } else if (tokens.check(TokenType.OPERATOR_EXCLAMATION)
                    && tokens.peek(1).type() == TokenType.OPERATOR_ONE_EQ) {
                tokens.consume(); // '!'
                tokens.consume(); // '='
                Expression right = parseRelational();
                left = new BinaryExpression(left, BinaryOperator.NOT_EQUAL, right,
                        SourceSpan.covering(left.span(), right.span()));
            } else {
                break;
            }
        }
        return left;
    }

    private Expression parseRelational() {
        Expression left = parseAdditive();
        while (true) {
            BinaryOperator op;
            if (tokens.match(TokenType.OPERATOR_LESS)) {
                op = BinaryOperator.LESS;
            } else if (tokens.match(TokenType.OPERATOR_LESS_EQ)) {
                op = BinaryOperator.LESS_EQ;
            } else if (tokens.match(TokenType.OPERATOR_GREATER)) {
                op = BinaryOperator.GREATER;
            } else if (tokens.match(TokenType.OPERATOR_GREATER_EQ)) {
                op = BinaryOperator.GREATER_EQ;
            } else {
                break;
            }
            Expression right = parseAdditive();
            left = new BinaryExpression(left, op, right, SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseAdditive() {
        Expression left = parseMultiplicative();
        while (true) {
            BinaryOperator op;
            if (tokens.match(TokenType.OPERATOR_PLUS)) {
                op = BinaryOperator.ADD;
            } else if (tokens.match(TokenType.OPERATOR_MINUS)) {
                op = BinaryOperator.SUBTRACT;
            } else {
                break;
            }
            Expression right = parseMultiplicative();
            left = new BinaryExpression(left, op, right, SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseMultiplicative() {
        Expression left = parseUnary();
        while (true) {
            BinaryOperator op;
            if (tokens.match(TokenType.OPERATOR_STAR)) {
                op = BinaryOperator.MULTIPLY;
            } else if (tokens.match(TokenType.OPERATOR_SLASH)) {
                op = BinaryOperator.DIVIDE;
            } else if (tokens.match(TokenType.OPERATOR_PERCENT)) {
                op = BinaryOperator.MODULO;
            } else {
                break;
            }
            Expression right = parseUnary();
            left = new BinaryExpression(left, op, right, SourceSpan.covering(left.span(), right.span()));
        }
        return left;
    }

    private Expression parseUnary() {
        UnaryOperator operator = null;
        if (tokens.match(TokenType.OPERATOR_TWO_PLUS)) {
            operator = UnaryOperator.PRE_INCREMENT;
        } else if (tokens.match(TokenType.OPERATOR_TWO_MINUS)) {
            operator = UnaryOperator.PRE_DECREMENT;
        } else if (tokens.match(TokenType.OPERATOR_EXCLAMATION)) {
            operator = UnaryOperator.NOT;
        } else if (tokens.match(TokenType.OPERATOR_MINUS)) {
            operator = UnaryOperator.NEGATIVE;
        } else if (tokens.match(TokenType.OPERATOR_PLUS)) {
            operator = UnaryOperator.POSITIVE;
        }
        if (operator != null) {
            Token opToken = tokens.previous();
            Expression operand = parseUnary();
            return new UnaryExpression(operator, operand, SourceSpan.covering(opToken.span(), operand.span()));
        }
        return parseCall();
    }

    private Expression parseCall() {
        Expression expr = parsePrimary();
        while (true) {
            if (tokens.match(TokenType.DELIMITER_LPAREN)) {
                List<Expression> arguments = new ArrayList<>();
                if (!tokens.check(TokenType.DELIMITER_RPAREN)) {
                    do {
                        arguments.add(parseExpression());
                    } while (tokens.match(TokenType.DELIMITER_COMMA));
                }
                Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after arguments");
                expr = new CallExpression(expr, arguments, SourceSpan.covering(expr.span(), rparen.span()));
            } else if (tokens.match(TokenType.DELIMITER_LBRACKET)) {
                Expression index = parseExpression();
                Token rbracket = consume(TokenType.DELIMITER_RBRACKET, "E1016", "Expected ']' after index");
                expr = new IndexExpression(expr, index, SourceSpan.covering(expr.span(), rbracket.span()));
            } else if (tokens.match(TokenType.OPERATOR_TWO_PLUS)) {
                Token opToken = tokens.previous();
                expr = new UnaryExpression(UnaryOperator.POST_INCREMENT, expr,
                        SourceSpan.covering(expr.span(), opToken.span()));
            } else if (tokens.match(TokenType.OPERATOR_TWO_MINUS)) {
                Token opToken = tokens.previous();
                expr = new UnaryExpression(UnaryOperator.POST_DECREMENT, expr,
                        SourceSpan.covering(expr.span(), opToken.span()));
            } else {
                break;
            }
        }
        return expr;
    }

    private Expression parsePrimary() {
        if (tokens.match(TokenType.LITERAL_INTEGER, TokenType.LITERAL_DECIMAL, TokenType.LITERAL_TEXT)) {
            Token token = tokens.previous();
            return new LiteralExpression(token.literal(), token.span());
        }
        if (tokens.match(TokenType.KEYWORD_TRUE)) {
            return new LiteralExpression(Boolean.TRUE, tokens.previous().span());
        }
        if (tokens.match(TokenType.KEYWORD_FALSE)) {
            return new LiteralExpression(Boolean.FALSE, tokens.previous().span());
        }
        if (tokens.match(TokenType.KEYWORD_SIZE)) {
            Token sizeToken = tokens.previous();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'size'");
            TypeNode targetType = parseType();
            Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after type name");
            return new SizeExpression(targetType, spanFrom(sizeToken, rparen));
        }
        if (tokens.match(TokenType.KEYWORD_LENGTH)) {
            Token lengthToken = tokens.previous();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'length'");
            Expression expression = parseExpression();
            Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after expression");
            return new LengthExpression(expression, spanFrom(lengthToken, rparen));
        }
        if (tokens.match(TokenType.KEYWORD_TYPE)) {
            Token typeToken = tokens.previous();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'type'");
            Expression expression = parseExpression();
            Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after expression");
            return new TypeExpression(expression, spanFrom(typeToken, rparen));
        }
        if (tokens.match(TokenType.KEYWORD_TYPECAST)) {
            Token castToken = tokens.previous();
            consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'typecast'");
            Expression expression = parseExpression();
            consume(TokenType.DELIMITER_COMMA, "E1026", "Expected ',' after typecast expression");
            TypeNode type = parseType();
            Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after type name");
            return new TypecastExpression(type, expression, spanFrom(castToken, rparen));
        }
        if (tokens.match(TokenType.INTERPOLATION_START)) {
            Token startToken = tokens.previous();
            List<Expression> parts = new ArrayList<>();
            while (!tokens.check(TokenType.INTERPOLATION_END) && !tokens.isAtEnd()) {
                if (tokens.match(TokenType.INTERPOLATION_TEXT)) {
                    Token textToken = tokens.previous();
                    parts.add(new LiteralExpression(textToken.literal(), textToken.span()));
                } else if (tokens.match(TokenType.DELIMITER_DOLLAR_LBRACE)) {
                    Token lbrace = tokens.previous();
                    if (tokens.match(TokenType.DELIMITER_RBRACE)) {
                        parts.add(new LiteralExpression("", spanFrom(lbrace, tokens.previous())));
                    } else {
                        Expression expr = parseExpression();
                        consume(TokenType.DELIMITER_RBRACE, "E1006",
                                "Expected '}' after expression in interpolated text");
                        parts.add(expr);
                    }
                } else {
                    Token current = tokens.peek();
                    throw recovery.fail("E1023",
                            "Expected text or expression in interpolated text, found '" + current.lexeme() + "'",
                            current.span());
                }
            }
            Token endToken = consume(TokenType.INTERPOLATION_END, "E1024", "Unterminated interpolated text");
            return new InterpolatedTextExpression(parts, spanFrom(startToken, endToken));
        }
        if (tokens.match(TokenType.IDENTIFIER)) {
            Token idToken = tokens.previous();
            if (tokens.match(TokenType.DELIMITER_ARROW)) {
                Token importedId = consume(TokenType.IDENTIFIER, "E1009", "Expected imported identifier name");
                IdentifierExpression identifier = new IdentifierExpression(importedId.lexeme(), importedId.span());
                return new ImportedIdentifierExpression(idToken.lexeme().toString(), identifier,
                        spanFrom(idToken, importedId));
            }
            return new IdentifierExpression(idToken.lexeme(), idToken.span());
        }
        if (tokens.match(TokenType.KEYWORD_SWITCH)) {
            return parseSwitchExpression(tokens.previous());
        }
        if (tokens.match(TokenType.DELIMITER_LPAREN)) {
            Token lparen = tokens.previous();
            Expression inner = parseExpression();
            Token rparen = consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after expression");
            return new GroupingExpression(inner, spanFrom(lparen, rparen));
        }
        if (tokens.match(TokenType.DELIMITER_LBRACE)) {
            List<Expression> elements = new ArrayList<>();
            Token lbrace = tokens.previous();
            if (!tokens.check(TokenType.DELIMITER_RBRACE)) {
                do {
                    elements.add(parseExpression());
                } while (tokens.match(TokenType.DELIMITER_COMMA));
            }
            Token rbrace = consume(TokenType.DELIMITER_RBRACE, "E1015", "Expected '}' after array literal");
            return new ArrayLiteralExpression(elements, spanFrom(lbrace, rbrace));
        }
        Token current = tokens.peek();
        throw recovery.fail("E1002", "Expected an expression, found '" + current.lexeme() + "'", current.span());
    }

    private SwitchExpression parseSwitchExpression(Token switchKeyword) {
        consume(TokenType.DELIMITER_LPAREN, "E1008", "Expected '(' after 'switch'");
        Expression target = parseExpression();
        consume(TokenType.DELIMITER_RPAREN, "E1003", "Expected ')' after switch target");
        consume(TokenType.DELIMITER_LBRACE, "E1007", "Expected '{' for 'switch' expression'");
        List<Expression> caseValues = new ArrayList<>();
        List<Expression> caseExpressions = new ArrayList<>();
        Expression defaultCase = null;
        while (!tokens.check(TokenType.DELIMITER_RBRACE) && !tokens.isAtEnd()) {
            int branchStart = tokens.getPosition();
            try {
                if (tokens.match(TokenType.KEYWORD_WHEN)) {
                    Expression caseValue = parseExpression();
                    consume(TokenType.DELIMITER_ARROW, "E1021", "Expected '->' after 'when' branch");
                    Expression caseExpression = parseExpression();
                    consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after branch expression");
                    caseValues.add(caseValue);
                    caseExpressions.add(caseExpression);
                } else if (tokens.match(TokenType.KEYWORD_OTHERWISE)) {
                    Token otherwiseToken = tokens.previous();
                    consume(TokenType.DELIMITER_ARROW, "E1021", "Expected '->' after 'otherwise' branch");
                    Expression defaultExpression = parseExpression();
                    consume(TokenType.DELIMITER_SEMICOLON, "E1005", "Expected ';' after branch expression");
                    if (defaultCase != null) {
                        recovery.reportAlways("E1019",
                                "A default 'otherwise' branch already exists in this 'switch' expression",
                                otherwiseToken.span());
                    } else {
                        defaultCase = defaultExpression;
                    }
                } else {
                    Token unknown = tokens.consume();
                    throw recovery.fail("E1020", "Expected 'when' or 'otherwise', found '" + unknown.lexeme() + "'",
                            unknown.span());
                }
            } catch (ParseException e) {
                recovery.synchronizeSwitchBranch(branchStart);
            }
        }
        Token closingBrace = consume(TokenType.DELIMITER_RBRACE, "E1006", "Expected '}' after 'switch' expression");
        if (defaultCase == null) {
            recovery.report("E1022", "A 'switch' expression must have an 'otherwise' branch", switchKeyword.span());
            defaultCase = new ErrorExpression(switchKeyword.span());
        }
        SourceSpan span = spanFrom(switchKeyword, closingBrace);
        return new SwitchExpression(target, caseValues, caseExpressions, defaultCase, span);
    }

    // ==========================================
    // Types
    // ==========================================

    private TypeNode parseType() {
        Token token = tokens.peek();
        if (isTypeStart(token.type())) {
            SourceSpan span = token.span();
            tokens.consume();
            List<Expression> dimensions = new ArrayList<>();
            while (tokens.match(TokenType.DELIMITER_LBRACKET)) {
                Expression size = null;
                if (!tokens.check(TokenType.DELIMITER_RBRACKET)) {
                    size = parseExpression();
                }
                Token rbracket = consume(TokenType.DELIMITER_RBRACKET, "E1014", "Expected ']' for array declaration");
                dimensions.add(size);
                span = spanFrom(token, rbracket);
            }
            boolean isArray = !dimensions.isEmpty();
            return new TypeNode(token.lexeme(), isArray, dimensions, span);
        }
        throw recovery.fail("E1001", "Expected type name, found '" + token.lexeme() + "'", token.span());
    }

    private boolean isTypeStart(TokenType type) {
        return type == TokenType.KEYWORD_INTEGER
                || type == TokenType.KEYWORD_DECIMAL
                || type == TokenType.KEYWORD_TEXT
                || type == TokenType.KEYWORD_BOOLEAN
                || type == TokenType.KEYWORD_VOID
                || type == TokenType.IDENTIFIER;
    }

    // ==========================================
    // Helper & Error Recovery Methods
    // ==========================================

    private boolean isDeclaration(Token startToken) {
        return (startToken.type() == TokenType.KEYWORD_FUNCTION)
                || (startToken.type() == TokenType.KEYWORD_GLOBAL
                        && this.tokens.peek(1).type() == TokenType.KEYWORD_FUNCTION)
                || (startToken.type() == TokenType.KEYWORD_NOEXPORT
                        && this.tokens.peek(1).type() == TokenType.KEYWORD_FUNCTION)
                || (startToken.type() == TokenType.KEYWORD_IMPORT);
    }

    private Token consume(TokenType expected, String code, String message) {
        return recovery.expect(expected, code, message);
    }

    private boolean isAssignable(Expression expression) {
        return expression instanceof IdentifierExpression || expression instanceof IndexExpression;
    }

    private Token lastConsumedOr(Token fallback, int startIndex) {
        if (tokens.getPosition() <= startIndex) {
            return fallback;
        }
        return tokens.previous();
    }

    private SourceSpan spanFrom(Token start, Token end) {
        if (start.span().sourceID() != end.span().sourceID()) {
            return start.span();
        }
        return SourceSpan.covering(start.span(), end.span());
    }

}