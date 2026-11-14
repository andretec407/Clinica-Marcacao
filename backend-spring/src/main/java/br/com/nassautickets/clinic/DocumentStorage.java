package br.com.nassautickets.clinic;

import br.com.nassautickets.common.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** Guarda o pedido médico em disco (fora do repositório) com nome aleatório. */
@Component
public class DocumentStorage {
    private static final List<String> ALLOWED = List.of(".pdf", ".png", ".jpg", ".jpeg");

    private final Path directory;

    public DocumentStorage(@Value("${nassau.upload-dir:uploads/medical-orders}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    /** Retorna o nome salvo, ou null quando nenhum arquivo foi enviado. */
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String extension = dot >= 0 ? original.substring(dot).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED.contains(extension)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Envie um pedido médico em PDF ou imagem.");
        }
        String name = UUID.randomUUID() + extension;
        try {
            Files.createDirectories(directory);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, directory.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível salvar o pedido médico.");
        }
        return name;
    }

    public void delete(String name) {
        if (name == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(name));
        } catch (IOException e) {
            // Melhor esforço: o arquivo órfão não afeta o funcionamento.
        }
    }

    public Path resolve(String name) {
        Path path = directory.resolve(name).normalize();
        if (!path.startsWith(directory)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Arquivo inválido.");
        }
        return path;
    }

    public static String contentType(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        return "image/jpeg";
    }
}
