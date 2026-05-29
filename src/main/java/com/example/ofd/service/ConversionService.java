package com.example.ofd.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.ofdrw.core.attachment.CT_Attachment;
import org.ofdrw.core.basicType.ST_Box;
import org.ofdrw.converter.ConvertHelper;
import org.ofdrw.converter.export.ImageExporter;
import org.ofdrw.converter.export.SVGExporter;
import org.ofdrw.converter.export.TextExporter;
import org.ofdrw.converter.ofdconverter.ImageConverter;
import org.ofdrw.converter.ofdconverter.PDFConverter;
import org.ofdrw.converter.ofdconverter.TextConverter;
import org.ofdrw.reader.OFDReader;
import org.ofdrw.reader.PageInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class ConversionService {

    private final Path workDir;

    public ConversionService(@Value("${app.work-dir:runtime/java-work}") String workDir) throws IOException {
        this.workDir = Paths.get(workDir).toAbsolutePath();
        Files.createDirectories(this.workDir);
    }

    public ConversionResult ofdToPdf(MultipartFile file) throws Exception {
        Path task = createTaskDir();
        try {
            Path input = saveUpload(file, task, ".ofd");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".pdf");
            ConvertHelper.toPdf(input, output);
            ensureOutput(output);
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            cleanup(task);
        }
    }

    public ConversionResult pdfToOfd(MultipartFile file) throws Exception {
        Path task = createTaskDir();
        PDFConverter converter = null;
        try {
            Path input = saveUpload(file, task, ".pdf");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
            converter = new PDFConverter(output);
            converter.convert(input);
            converter.close();
            converter = null;
            ensureOutput(output);
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            if (converter != null) {
                converter.close();
            }
            cleanup(task);
        }
    }

    public ConversionResult ofdToImages(MultipartFile file, String type, double ppm) throws Exception {
        String imageType = normalizeImageType(type);
        double safePpm = clamp(ppm, 4, 40);
        Path task = createTaskDir();
        try {
            Path input = saveUpload(file, task, ".ofd");
            Path outDir = task.resolve("images");
            Files.createDirectories(outDir);
            ImageExporter exporter = new ImageExporter(input, outDir, imageType, safePpm);
            try {
                exporter.export();
            } finally {
                exporter.close();
            }
            byte[] zip = zipDirectory(outDir);
            return new ConversionResult(baseName(file.getOriginalFilename()) + "-images.zip", zip);
        } finally {
            cleanup(task);
        }
    }

    public ConversionResult ofdToHtml(MultipartFile file) throws Exception {
        Path task = createTaskDir();
        try {
            Path input = saveUpload(file, task, ".ofd");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".html");

            Path outDir = task.resolve("html-images");
            Files.createDirectories(outDir);
            ImageExporter imageExporter = new ImageExporter(input, outDir, "png", 15);
            try {
                imageExporter.export();
            } finally {
                imageExporter.close();
            }

            Files.write(output, htmlFromImages(outDir, file.getOriginalFilename()).getBytes(StandardCharsets.UTF_8));
            ensureOutput(output);
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            cleanup(task);
        }
    }

    public ConversionResult ofdToSvg(MultipartFile file, double ppm) throws Exception {
        double safePpm = clamp(ppm, 4, 40);
        Path task = createTaskDir();
        SVGExporter exporter = null;
        try {
            Path input = saveUpload(file, task, ".ofd");
            Path outDir = task.resolve("svg");
            Files.createDirectories(outDir);
            exporter = new SVGExporter(input, outDir, safePpm);
            exporter.export();
            exporter.close();
            exporter = null;
            byte[] zip = zipDirectory(outDir);
            return new ConversionResult(baseName(file.getOriginalFilename()) + "-svg.zip", zip);
        } finally {
            if (exporter != null) {
                exporter.close();
            }
            cleanup(task);
        }
    }

    public ConversionResult ofdToText(MultipartFile file) throws Exception {
        Path task = createTaskDir();
        TextExporter exporter = null;
        try {
            Path input = saveUpload(file, task, ".ofd");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".txt");
            exporter = new TextExporter(input, output);
            exporter.export();
            exporter.close();
            exporter = null;
            if (!Files.exists(output) || Files.size(output) <= 0) {
                Files.write(output, "未提取到可复制文字。该文件可能是图片型 OFD，图片型 OFD 无法直接提取文字；如需文字内容，请先使用 OCR 识别。".getBytes(StandardCharsets.UTF_8));
            }
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            if (exporter != null) {
                exporter.close();
            }
            cleanup(task);
        }
    }

    public ConversionResult pdfToImages(MultipartFile file, String type, float dpi) throws Exception {
        String imageType = normalizeImageType(type);
        float safeDpi = (float) clamp(dpi, 72, 300);
        Path task = createTaskDir();
        try {
            Path input = saveUpload(file, task, ".pdf");
            Path outDir = task.resolve("images");
            Files.createDirectories(outDir);
            try (PDDocument document = PDDocument.load(input.toFile())) {
                PDFRenderer renderer = new PDFRenderer(document);
                for (int i = 0; i < document.getNumberOfPages(); i++) {
                    BufferedImage image = renderer.renderImageWithDPI(i, safeDpi, ImageType.RGB);
                    String filename = String.format(Locale.ROOT, "page-%04d.%s", i + 1, imageType);
                    ImageIO.write(image, imageType, outDir.resolve(filename).toFile());
                }
            }
            byte[] zip = zipDirectory(outDir);
            return new ConversionResult(baseName(file.getOriginalFilename()) + "-images.zip", zip);
        } finally {
            cleanup(task);
        }
    }

    public ConversionResult imageToOfd(MultipartFile file, double ppm) throws Exception {
        double safePpm = clamp(ppm, 4, 40);
        Path task = createTaskDir();
        ImageConverter converter = null;
        try {
            Path input = saveUpload(file, task, ".png", ".jpg", ".jpeg", ".bmp");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
            converter = new ImageConverter(output);
            converter.setPPM(safePpm);
            converter.convert(input);
            converter.close();
            converter = null;
            ensureOutput(output);
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            if (converter != null) {
                converter.close();
            }
            cleanup(task);
        }
    }

    public ConversionResult textToOfd(MultipartFile file, double fontSize) throws Exception {
        double safeFontSize = clamp(fontSize, 8, 48);
        Path task = createTaskDir();
        TextConverter converter = null;
        try {
            Path input = saveUpload(file, task, ".txt");
            Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
            converter = new TextConverter(output);
            converter.setFontSize(safeFontSize);
            converter.convert(input);
            converter.close();
            converter = null;
            ensureOutput(output);
            return new ConversionResult(output.getFileName().toString(), Files.readAllBytes(output));
        } finally {
            if (converter != null) {
                converter.close();
            }
            cleanup(task);
        }
    }

    public Map<String, Object> ofdInfo(MultipartFile file) throws Exception {
        Path task = createTaskDir();
        OFDReader reader = null;
        try {
            Path input = saveUpload(file, task, ".ofd");
            reader = new OFDReader(input);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("success", true);
            data.put("filename", file.getOriginalFilename());
            data.put("size", Files.size(input));
            data.put("pages", reader.getNumberOfPages());
            data.put("hasSignature", reader.hasSignature());
            data.put("attachments", attachments(reader));
            data.put("pageSizes", pageSizes(reader));
            return data;
        } finally {
            if (reader != null) {
                reader.close();
            }
            cleanup(task);
        }
    }

    private Path createTaskDir() throws IOException {
        return Files.createDirectories(workDir.resolve(UUID.randomUUID().toString().replace("-", "")));
    }

    private Path saveUpload(MultipartFile file, Path task, String... expectedSuffixes) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要转换的文件");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lowerName = name.toLowerCase(Locale.ROOT);
        boolean matched = false;
        for (String suffix : expectedSuffixes) {
            if (lowerName.endsWith(suffix)) {
                matched = true;
                break;
            }
        }
        if (!matched) {
            throw new IllegalArgumentException("只支持 " + String.join("、", expectedSuffixes) + " 文件");
        }
        Path input = task.resolve(safeFilename(name));
        file.transferTo(input.toFile());
        if (Files.size(input) <= 0) {
            throw new IllegalArgumentException("上传文件为空");
        }
        return input;
    }

    private List<Map<String, Object>> pageSizes(OFDReader reader) {
        List<Map<String, Object>> pages = new ArrayList<>();
        for (PageInfo pageInfo : reader.getPageList()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("index", pageInfo.getIndex());
            item.put("pageNo", pageInfo.getPageN());
            ST_Box size = pageInfo.getSize();
            if (size != null) {
                item.put("width", size.getWidth());
                item.put("height", size.getHeight());
            }
            pages.add(item);
        }
        return pages;
    }

    private List<Map<String, Object>> attachments(OFDReader reader) {
        List<Map<String, Object>> items = new ArrayList<>();
        List<CT_Attachment> attachments = reader.getAttachmentList();
        if (attachments == null) {
            return items;
        }
        for (CT_Attachment attachment : attachments) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", attachment.getID());
            item.put("name", attachment.getAttachmentName());
            item.put("format", attachment.getFormat());
            item.put("size", attachment.getSize());
            item.put("visible", attachment.getVisible());
            item.put("usage", attachment.getUsage());
            items.add(item);
        }
        return items;
    }

    private void ensureOutput(Path output) throws IOException {
        if (!Files.exists(output) || Files.size(output) <= 0) {
            throw new IOException("转换失败，输出文件为空");
        }
    }

    private byte[] zipDirectory(Path dir) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
            Files.list(dir)
                    .filter(Files::isRegularFile)
                    .sorted()
                    .forEach(path -> {
                        try {
                            zip.putNextEntry(new ZipEntry(path.getFileName().toString()));
                            Files.copy(path, zip);
                            zip.closeEntry();
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        if (buffer.size() == 0) {
            throw new IOException("转换失败，没有生成图片");
        }
        return buffer.toByteArray();
    }

    private String htmlFromImages(Path imageDir, String title) throws IOException {
        List<Path> images = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.list(imageDir)) {
            stream.filter(Files::isRegularFile)
                    .sorted()
                    .forEach(images::add);
        }
        if (images.isEmpty()) {
            throw new IOException("转换失败，没有生成 HTML 页面图片");
        }

        StringBuilder html = new StringBuilder();
        html.append("<!doctype html>\n")
                .append("<html lang=\"zh-CN\">\n")
                .append("<head>\n")
                .append("  <meta charset=\"utf-8\">\n")
                .append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("  <title>").append(escapeHtml(title == null ? "OFD 预览" : title)).append("</title>\n")
                .append("  <style>\n")
                .append("    body{margin:0;background:#eef2f7;font-family:Arial,\"Microsoft YaHei\",sans-serif;}\n")
                .append("    main{width:min(1120px,calc(100vw - 32px));margin:24px auto;display:grid;gap:18px;}\n")
                .append("    .page{background:#fff;border:1px solid #d8e1ed;box-shadow:0 12px 30px rgba(20,34,56,.12);padding:10px;}\n")
                .append("    img{display:block;width:100%;height:auto;}\n")
                .append("  </style>\n")
                .append("</head>\n")
                .append("<body><main>\n");
        for (Path image : images) {
            String encoded = Base64.getEncoder().encodeToString(Files.readAllBytes(image));
            html.append("  <section class=\"page\"><img alt=\"page\" src=\"data:image/png;base64,")
                    .append(encoded)
                    .append("\"></section>\n");
        }
        html.append("</main></body>\n</html>\n");
        return html.toString();
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private String normalizeImageType(String type) {
        String value = type == null ? "png" : type.toLowerCase(Locale.ROOT).trim();
        if ("jpeg".equals(value)) {
            return "jpg";
        }
        if (!"png".equals(value) && !"jpg".equals(value)) {
            throw new IllegalArgumentException("图片格式只支持 png 或 jpg");
        }
        return value;
    }

    private double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || value <= 0) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private String safeFilename(String filename) {
        String value = filename == null ? "input" : filename.replace('\\', '/');
        value = value.substring(value.lastIndexOf('/') + 1);
        value = value.replaceAll("[^A-Za-z0-9._-]", "_");
        return value.isEmpty() ? "input" : value;
    }

    private String baseName(String filename) {
        String safe = safeFilename(filename);
        int dot = safe.lastIndexOf('.');
        return dot > 0 ? safe.substring(0, dot) : safe;
    }

    private void cleanup(Path task) {
        if (task == null || !Files.exists(task)) {
            return;
        }
        try {
            Files.walk(task)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // Best-effort cleanup.
                        }
                    });
        } catch (IOException ignored) {
            // Best-effort cleanup.
        }
    }
}
