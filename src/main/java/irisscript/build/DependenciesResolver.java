package irisscript.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import irisscript.ast.CompilationUnit;
import irisscript.ast.declarations.Declaration;
import irisscript.ast.declarations.ImportDeclaration;
import irisscript.diagnostics.DiagnosticCode;
import irisscript.diagnostics.DiagnosticSeverity;
import irisscript.diagnostics.DiagnosticsCollector;
import irisscript.lexer.IrisLexer;
import irisscript.parser.IrisParser;
import irisscript.source.SourceFile;
import irisscript.source.SourceManager;
import irisscript.source.SourcePaths;

public final class DependenciesResolver {

    private static final String STD_PREFIX = "std:";

    private final SourceManager sourceManager;

    private final DiagnosticsCollector diagnosticsCollector;

    private final Map<String, CompilationUnit> parsedUnits = new HashMap<>();

    public DependenciesResolver(SourceManager sourceManager, DiagnosticsCollector diagnosticsCollector) {
        this.sourceManager = sourceManager;
        this.diagnosticsCollector = diagnosticsCollector;
    }

    public boolean detectAndAdd(List<CompilationUnit> units, IrisLexer lexer, IrisParser parser) throws IOException {
        for (CompilationUnit unit : units) {
            parsedUnits.put(unit.sourceFileName(), unit);
        }
        Set<String> visited = new HashSet<>();
        List<CompilationUnit> ordered = new ArrayList<>();
        boolean successfulPass = true;
        for (CompilationUnit unit : units) {
            successfulPass &= visit(unit, visited, ordered, lexer, parser);
        }
        units.clear();
        units.addAll(ordered);
        return successfulPass;
    }

    private boolean visit(CompilationUnit unit, Set<String> visited, List<CompilationUnit> ordered, IrisLexer lexer,
            IrisParser parser) throws IOException {
        if (!visited.add(unit.sourceFileName())) {
            return true;
        }
        boolean successfulPass = true;
        for (Declaration declaration : unit.declarations()) {
            if (!(declaration instanceof ImportDeclaration importDeclaration)) {
                continue;
            }
            String name = importDeclaration.resolvedName();
            CompilationUnit dependency = parsedUnits.get(name);
            if (dependency == null) {
                if (name.startsWith(STD_PREFIX)) {
                    dependency = loadStandardLibrary(name, lexer, parser);
                    if (dependency == null) {
                        diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E4001"),
                                "Standard library '" + name.substring(STD_PREFIX.length()) + "' was not found",
                                importDeclaration.span());
                        successfulPass = false;
                    }
                } else if (!unit.sourceFileName().startsWith(STD_PREFIX)) {
                    // A missing file is left for the analyzer to report (E2048).
                    dependency = loadFile(name, lexer, parser);
                }
            }
            if (dependency != null) {
                successfulPass &= visit(dependency, visited, ordered, lexer, parser);
            }
        }
        ordered.add(unit);
        return successfulPass;
    }

    private CompilationUnit loadStandardLibrary(String name, IrisLexer lexer, IrisParser parser) throws IOException {
        String resource = "stdlib/" + name.substring(STD_PREFIX.length());
        try (InputStream stream = CompilerServices.class.getClassLoader().getResourceAsStream(resource)) {
            if (stream == null || resource.contains("..")) {
                return null;
            }
            String code = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return parse(sourceManager.register(name, code), lexer, parser);
        }
    }

    private CompilationUnit loadFile(String name, IrisLexer lexer, IrisParser parser) throws IOException {
        if (!name.toLowerCase().endsWith(".iris") || !Files.isRegularFile(Path.of(name))) {
            return null;
        }
        return parse(sourceManager.load(Path.of(name)), lexer, parser);
    }

    private CompilationUnit parse(SourceFile source, IrisLexer lexer, IrisParser parser) {
        CompilationUnit unit = parser.parse(lexer.tokenize(source), source.getName());
        parsedUnits.put(source.getName(), unit);
        return unit;
    }

    public static String resolveModuleName(String moduleName, String importerName) {
        try {
            if (moduleName.startsWith(STD_PREFIX)) {
                String library = Path.of(moduleName.substring(STD_PREFIX.length())).normalize().toString();
                return STD_PREFIX + library.replace('\\', '/');
            }
            if (importerName.startsWith(STD_PREFIX)) {
                return moduleName;
            }
            Path importer = Path.of(importerName).toAbsolutePath();
            return SourcePaths.canonical(importer.resolveSibling(moduleName)).toString();
        } catch (InvalidPathException exception) {
            return moduleName;
        }
    }

    public static String resolveModuleName(ImportDeclaration importDeclaration) {
        return importDeclaration.resolvedName();
    }

}