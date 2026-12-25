package irisscript.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import irisscript.ast.CompilationUnit;
import irisscript.ast.declarations.Declaration;
import irisscript.ast.declarations.ImportDeclaration;
import irisscript.diagnostics.DiagnosticCode;
import irisscript.diagnostics.DiagnosticSeverity;
import irisscript.diagnostics.DiagnosticsCollector;
import irisscript.lexer.IrisLexer;
import irisscript.lexer.TokenStream;
import irisscript.parser.IrisParser;
import irisscript.source.SourceFile;
import irisscript.source.SourceManager;

public final class DependenciesResolver {

    private final SourceManager sourceManager;

    private final DiagnosticsCollector diagnosticsCollector;

    private static final Path workingDirectory = Path.of(System.getProperty("user.dir"));

    public DependenciesResolver(SourceManager sourceManager, DiagnosticsCollector diagnosticsCollector) {
        this.sourceManager = sourceManager;
        this.diagnosticsCollector = diagnosticsCollector;
    }

    public boolean detectAndAdd(List<CompilationUnit> units, IrisLexer lexer, IrisParser parser) throws IOException {
        List<CompilationUnit> standardDependencies = new ArrayList<>();
        Set<String> importedStdPaths = new HashSet<>();
        boolean successfulPass = true;
        for (CompilationUnit unit : units) {
            for (Declaration declaration : unit.declarations()) {
                if (!(declaration instanceof ImportDeclaration importDeclaration)) {
                    continue;
                }
                if (!importDeclaration.moduleName().startsWith("std:")) {
                    continue;
                }
                int validPartIndex = importDeclaration.moduleName().indexOf(":") + 1;
                String validNamePart = importDeclaration.moduleName().substring(validPartIndex);
                String stdlibPath = Path.of("stdlib", validNamePart).normalize().toString().replace('\\', '/');
                if (!stdlibPath.startsWith("stdlib/")) {
                    diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E4001"),
                            "Standard library '" + validNamePart + "' was not found", importDeclaration.span());
                    successfulPass = false;
                    continue;
                }
                if (importedStdPaths.contains(stdlibPath)) {
                    continue;
                }
                InputStream stream = CompilerServices.class.getClassLoader().getResourceAsStream(stdlibPath);
                if (stream == null) {
                    diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E4001"),
                            "Standard library '" + validNamePart + "' was not found", importDeclaration.span());
                    successfulPass = false;
                    continue;
                }
                String libraryCode = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                SourceFile logicalFile = sourceManager.register(importDeclaration.moduleName(), libraryCode);
                TokenStream libraryTokenized = lexer.tokenize(logicalFile);
                CompilationUnit libraryParsed = parser.parse(libraryTokenized, importDeclaration.moduleName());
                standardDependencies.add(libraryParsed);
                importedStdPaths.add(stdlibPath);
            }
        }
        units.addAll(standardDependencies);
        return successfulPass;
    }

    public static final String resolveModuleName(ImportDeclaration importDeclaration) {
        if (importDeclaration.moduleName().startsWith("std:")) {
            return importDeclaration.moduleName();
        } else {
            return workingDirectory.resolve(importDeclaration.moduleName()).toString();
        }
    }

}