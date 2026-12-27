package irisscript.build;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import irisscript.ast.CompilationUnit;
import irisscript.ast.declarations.FunctionDeclaration;
import irisscript.cli.CompilerOptions;
import irisscript.diagnostics.DiagnosticsCollector;
import irisscript.diagnostics.DiagnosticCode;
import irisscript.diagnostics.DiagnosticSeverity;
import irisscript.codegen.GeneratedSource;
import irisscript.codegen.JavaCodeGenerator;
import irisscript.codegen.SpecialGenerationException;
import irisscript.semantic.SemanticModel;
import irisscript.lexer.IrisLexer;
import irisscript.lexer.TokenStream;
import irisscript.parser.IrisParser;
import irisscript.semantic.IrisSemanticAnalyzer;
import irisscript.source.SourceManager;

public final class CompilerServices {

    private static final String GENERATED_PACKAGE = "irisscript.generated";

    private static final String LAUNCHER_CLASS = GENERATED_PACKAGE + ".IrisLauncher";

    private CompilerServices() {
    }

    public static List<CompilationUnit> build(SourceManager sourceManager, CompilerOptions options,
            DiagnosticsCollector diagnosticsCollector) {
        AnalysisResult analysis = analyze(sourceManager, diagnosticsCollector);
        List<CompilationUnit> units = analysis.units();
        if (diagnosticsCollector.hasErrors() || units.isEmpty()) {
            return units;
        }
        Path outputDirectory = Path.of(options.getOutputDirectory()).toAbsolutePath().normalize();
        Path generatedDirectory = outputDirectory.resolve("irisscript/generated");
        try {
            deleteTree(generatedDirectory);
            List<GeneratedSource> generatedSources = new JavaCodeGenerator(analysis.semanticModel())
                    .generate(units, sourceManager);
            for (GeneratedSource generated : generatedSources) {
                Path outputFile = outputDirectory.resolve(generated.fileName()).normalize();
                if (!outputFile.startsWith(outputDirectory)) {
                    throw new IOException("Generated output path escapes the output directory");
                }
                Files.createDirectories(outputFile.getParent());
                Files.writeString(outputFile, generated.source(), StandardCharsets.UTF_8);
            }
        } catch (SpecialGenerationException exception) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode(exception.code),
                    "Failed to generate Java source: " + exception.message, exception.span);
        } catch (IOException | RuntimeException exception) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3001"),
                    "Failed to generate Java source: " + exception.getMessage(), units.get(0).span());
        }
        return units;
    }

    public static int run(SourceManager sourceManager, CompilerOptions options,
            DiagnosticsCollector diagnosticsCollector) {
        List<CompilationUnit> units = build(sourceManager, options, diagnosticsCollector);
        if (diagnosticsCollector.hasErrors() || sourceManager.getNumberOfFiles() == 0) {
            return 1;
        }
        Path outputDirectory = Path.of(options.getOutputDirectory()).toAbsolutePath().normalize();
        Path generatedDirectory = outputDirectory.resolve("irisscript/generated");
        Path launcherSource = generatedDirectory.resolve("IrisLauncher.java");
        if (!Files.isRegularFile(launcherSource)) {
            reportEntryPointProblem(units, sourceManager, diagnosticsCollector);
            return 1;
        }
        try {
            List<String> javaFiles;
            try (Stream<Path> paths = Files.walk(generatedDirectory)) {
                javaFiles = paths.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".java"))
                        .map(Path::toString).sorted().toList();
            }
            if (javaFiles.isEmpty()) {
                throw new IOException("No generated Java source files were found");
            }
            JdkLocator.Toolchain jdk = JdkLocator.locate();
            Path javac = jdk.javac();
            List<String> compileCommand = new ArrayList<>();
            compileCommand.add(javac.toString());
            compileCommand.add("-encoding");
            compileCommand.add("UTF-8");
            compileCommand.add("-d");
            compileCommand.add(outputDirectory.toString());
            compileCommand.addAll(javaFiles);
            Process compileProcess = new ProcessBuilder(compileCommand).inheritIO().start();
            int compileExit = compileProcess.waitFor();
            if (compileExit != 0) {
                return compileExit;
            }
            Path java = jdk.java();
            List<String> runCommand = new ArrayList<>();
            runCommand.add(java.toString());
            runCommand.add("-cp");
            runCommand.add(outputDirectory.toString());
            runCommand.add(LAUNCHER_CLASS);
            runCommand.addAll(options.getProgramArguments());
            Process runProcess = new ProcessBuilder(runCommand).inheritIO().start();
            return runProcess.waitFor();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3003"),
                    "Program execution was interrupted.", sourceManager.get(0).getSpan(0, 0));
            return 130;
        } catch (IOException | RuntimeException exception) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3004"),
                    "Failed to compile or execute generated Java: " + exception.getMessage(),
                    sourceManager.get(0).getSpan(0, 0));
            return 1;
        }
    }

    private static void reportEntryPointProblem(List<CompilationUnit> units, SourceManager sourceManager,
            DiagnosticsCollector diagnosticsCollector) {
        List<FunctionDeclaration> mains = units.stream()
                .flatMap(unit -> unit.declarations().stream())
                .filter(declaration -> declaration instanceof FunctionDeclaration function
                        && function.name().equals("main"))
                .map(FunctionDeclaration.class::cast)
                .toList();
        if (mains.isEmpty()) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3002"),
                    "Nothing to run: no 'main' function and no top-level statements",
                    sourceManager.get(0).getSpan(0, 0));
            return;
        }
        if (mains.size() == 1) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3006"),
                    "'main' must return void and take no parameters", mains.get(0).span());
            return;
        }
        for (FunctionDeclaration main : mains) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E3007"),
                    "Multiple 'main' functions: a program can have only one", main.span());
        }
    }

    public static void help() {
        System.out.println("IrisScript Compiler v1.6");
        System.out.println("Usage: irisscript <command> [options]");
        System.out.println("Commands:");
        System.out.println("  build  Build the project and compile source code to Java Source Code");
        System.out.println("  run    Build, compile generated Java, and execute the program");
        System.out.println("  help   Show this help message");
        System.out.println("Options:");
        System.out.println("  [-o / --output]    set a specified output directory");
        System.out.println("  [-nc / --no-color] report diagnostics without terminal color codes");
        System.out.println("  --                 pass remaining arguments to the IrisScript program");
    }

    private record AnalysisResult(List<CompilationUnit> units, SemanticModel semanticModel) {
    }

    private static AnalysisResult analyze(SourceManager sourceManager, DiagnosticsCollector diagnosticsCollector) {
        IrisLexer lexer = new IrisLexer(diagnosticsCollector);
        IrisParser parser = new IrisParser(diagnosticsCollector);
        IrisSemanticAnalyzer analyzer = new IrisSemanticAnalyzer(diagnosticsCollector);
        List<CompilationUnit> units = new ArrayList<>();
        for (int i = 0; i < sourceManager.getNumberOfFiles(); i++) {
            TokenStream tokens = lexer.tokenize(sourceManager.get(i));
            units.add(parser.parse(tokens, sourceManager.get(i).getName()));
        }
        DependenciesResolver resolver = new DependenciesResolver(sourceManager, diagnosticsCollector);
        try {
            if (!resolver.detectAndAdd(units, lexer, parser)) {
                return new AnalysisResult(List.of(), null);
            }
        } catch (IOException exception) {
            diagnosticsCollector.report(DiagnosticSeverity.ERROR, new DiagnosticCode("E4002"),
                    "Internal error occured while resolving standard libraries", null);
            return new AnalysisResult(List.of(), null);
        }
        // Analysing a partly parsed program only produces misleading errors.
        if (diagnosticsCollector.hasErrors()) {
            return new AnalysisResult(List.copyOf(units), null);
        }
        SemanticModel semanticModel = analyzer.analyze(units);
        return new AnalysisResult(List.copyOf(units), semanticModel);
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root))
            return;
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

}