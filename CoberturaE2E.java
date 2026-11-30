import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.jacoco.core.analysis.*;
import org.jacoco.core.runtime.*;
import org.jacoco.core.tools.ExecFileLoader;
import org.jacoco.report.*;
import org.jacoco.report.html.HTMLFormatter;
import org.jacoco.report.xml.XMLFormatter;

/**
 * Coleta os probes JaCoCo da API e do APK e gera os relatórios. Confere compatibilidade dos
 * identificadores de classe para evitar combinar bytecodes de versões diferentes.
 */
public class CoberturaE2E {
  public static void main(String[] a) throws Exception {
    if (a[0].equals("merge")) {
      ExecFileLoader merged = new ExecFileLoader();
      Map<String, Long> ids = new HashMap<>();
      for (int i = 2; i < a.length; i++) {
        ExecFileLoader part = new ExecFileLoader();
        part.load(new File(a[i]));
        for (var entry : part.getExecutionDataStore().getContents()) {
          Long previous = ids.putIfAbsent(entry.getName(), entry.getId());
          if (previous != null && previous.longValue() != entry.getId())
            throw new IllegalArgumentException(
                "Bytecode diferente para " + entry.getName() + "; combinação recusada");
        }
        merged.load(new File(a[i]));
      }
      merged.save(new File(a[1]), false);
      return;
    }
    if (a[0].equals("dump")) {
      ExecFileLoader data = new ExecFileLoader();
      try (Socket socket = new Socket("127.0.0.1", 6301)) {
        RemoteControlWriter writer = new RemoteControlWriter(socket.getOutputStream());
        RemoteControlReader reader = new RemoteControlReader(socket.getInputStream());
        reader.setSessionInfoVisitor(data.getSessionInfoStore());
        reader.setExecutionDataVisitor(data.getExecutionDataStore());
        writer.visitDumpCommand(true, a.length > 2 && Boolean.parseBoolean(a[2]));
        reader.read();
      }
      data.save(new File(a[1]), false);
      return;
    }
    ExecFileLoader data = new ExecFileLoader();
    data.load(new File(a[1]));
    CoverageBuilder coverage = new CoverageBuilder();
    new Analyzer(data.getExecutionDataStore(), coverage).analyzeAll(new File(a[2]));
    IBundleCoverage bundle = coverage.getBundle(a[5]);
    File dir = new File(a[4]);
    dir.mkdirs();
    List<String> mismatch = new ArrayList<>();
    int matched = 0;
    for (var cls : coverage.getNoMatchClasses()) mismatch.add(cls.getName());
    for (var cls : coverage.getClasses()) {
      if (data.getExecutionDataStore().get(cls.getId()) != null) matched++;
    }
    String json =
        "{\"classes_analisadas\":"
            + coverage.getClasses().size()
            + ",\"classes_com_id_compativel\":"
            + matched
            + ",\"classes_incompativeis\":["
            + String.join(",", mismatch.stream().map(x -> "\"" + x + "\"").toList())
            + "]}";
    Files.writeString(
        new File(dir, "compatibilidade_bytecode.json").toPath(), json, StandardCharsets.UTF_8);
    if (!mismatch.isEmpty())
      throw new IllegalArgumentException(
          "Classes incompatíveis com a execução; não apresentar cobertura como válida: "
              + mismatch);
    IReportVisitor html = new HTMLFormatter().createVisitor(new FileMultiReportOutput(dir));
    html.visitInfo(
        data.getSessionInfoStore().getInfos(), data.getExecutionDataStore().getContents());
    html.visitBundle(bundle, new DirectorySourceFileLocator(new File(a[3]), "UTF-8", 4));
    html.visitEnd();
    try (FileOutputStream out = new FileOutputStream(new File(dir, "jacoco.xml"))) {
      IReportVisitor xml = new XMLFormatter().createVisitor(out);
      xml.visitInfo(
          data.getSessionInfoStore().getInfos(), data.getExecutionDataStore().getContents());
      xml.visitBundle(bundle, new DirectorySourceFileLocator(new File(a[3]), "UTF-8", 4));
      xml.visitEnd();
    }
    System.out.println(
        bundle.getName()
            + " linhas "
            + bundle.getLineCounter().getCoveredCount()
            + "/"
            + bundle.getLineCounter().getTotalCount());
  }
}
