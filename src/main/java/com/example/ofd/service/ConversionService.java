package com.example.ofd.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.ofdrw.core.attachment.CT_Attachment;
import org.ofdrw.core.basicType.ST_Box;
import org.ofdrw.converter.export.HTMLExporter;
import org.ofdrw.converter.export.ImageExporter;
import org.ofdrw.converter.export.PDFExporterPDFBox;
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
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class ConversionService {

    private final Path workDir;
    private final Semaphore conversionSlots;
    private final int maxConcurrentConversions;

    public ConversionService(@Value("${app.work-dir:runtime/java-work}") String workDir,
                             @Value("${app.max-concurrent-conversions:5}") int maxConcurrentConversions) throws IOException {
        this.workDir = Paths.get(workDir).toAbsolutePath();
        this.maxConcurrentConversions = Math.max(1, maxConcurrentConversions);
        this.conversionSlots = new Semaphore(this.maxConcurrentConversions, true);
        Files.createDirectories(this.workDir);
    }

    public ConversionResult ofdToPdf(MultipartFile file, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".pdf");
                int[] indexes = parsePageRange(pageRange);
                try (PDFExporterPDFBox exporter = new PDFExporterPDFBox(input, output)) {
                    exporter.export(indexes);
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult pdfToOfd(MultipartFile file,
                                     String pageRange,
                                     boolean copyAttachments,
                                     boolean copyBookmarks,
                                     double uupmm) throws Exception {
        return withConversionSlot(() -> {
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".pdf");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
                int[] indexes = parsePageRange(pageRange);
                try (PDFConverter converter = new PDFConverter(output)) {
                    converter.setEnableCopyAttachFiles(copyAttachments);
                    converter.setEnableCopyBookmarks(copyBookmarks);
                    if (uupmm > 0) {
                        converter.setUUPMM(uupmm);
                    }
                    converter.convert(input, indexes);
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult ofdToImages(MultipartFile file, String type, double ppm, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            String imageType = normalizeImageType(type, true);
            double safePpm = clamp(ppm, 4, 40);
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                Path outDir = task.resolve("images");
                Files.createDirectories(outDir);
                int[] indexes = parsePageRange(pageRange);
                try (ImageExporter exporter = new ImageExporter(input, outDir, imageType, safePpm)) {
                    exporter.export(indexes);
                }
                Path zipOutput = task.resolve(baseName(file.getOriginalFilename()) + "-images.zip");
                zipDirectoryToDisk(outDir, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult ofdToHtml(MultipartFile file, String mode, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".html");
                int[] indexes = parsePageRange(pageRange);
                String safeMode = mode == null ? "standard" : mode.trim().toLowerCase(Locale.ROOT);
                if ("image".equals(safeMode)) {
                    Path outDir = task.resolve("html-images");
                    Files.createDirectories(outDir);
                    try (ImageExporter imageExporter = new ImageExporter(input, outDir, "png", 15)) {
                        imageExporter.export(indexes);
                    }
                    Files.write(output, htmlFromImages(outDir, file.getOriginalFilename()).getBytes(StandardCharsets.UTF_8));
                } else {
                    try (HTMLExporter exporter = new HTMLExporter(input, output)) {
                        exporter.export(indexes);
                    }
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult ofdToSvg(MultipartFile file, double ppm, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            double safePpm = clamp(ppm, 4, 40);
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                Path outDir = task.resolve("svg");
                Files.createDirectories(outDir);
                int[] indexes = parsePageRange(pageRange);
                try (SVGExporter exporter = new SVGExporter(input, outDir, safePpm)) {
                    exporter.export(indexes);
                }
                Path zipOutput = task.resolve(baseName(file.getOriginalFilename()) + "-svg.zip");
                zipDirectoryToDisk(outDir, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult ofdToText(MultipartFile file, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".txt");
                int[] indexes = parsePageRange(pageRange);
                try (TextExporter exporter = new TextExporter(input, output)) {
                    exporter.export(indexes);
                }
                if (!Files.exists(output) || Files.size(output) <= 0) {
                    Files.write(output, "未提取到可复制文字。该文件可能是图片型 OFD，图片型 OFD 无法直接提取文字；如需文字内容，请先使用 OCR 识别。".getBytes(StandardCharsets.UTF_8));
                }
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult pdfToImages(MultipartFile file, String type, float dpi, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            String imageType = normalizeImageType(type, false);
            float safeDpi = (float) clamp(dpi, 72, 300);
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".pdf");
                Path outDir = task.resolve("images");
                Files.createDirectories(outDir);
                try (PDDocument document = PDDocument.load(input.toFile())) {
                    PDFRenderer renderer = new PDFRenderer(document);
                    int[] indexes = parsePageRange(pageRange, document.getNumberOfPages());
                    int[] pages = indexes == null ? allIndexes(document.getNumberOfPages()) : indexes;
                    int outputIndex = 1;
                    for (int pageIndex : pages) {
                        BufferedImage image = renderer.renderImageWithDPI(pageIndex, safeDpi, ImageType.RGB);
                        String filename = String.format(Locale.ROOT, "page-%04d.%s", outputIndex++, imageType);
                        ImageIO.write(image, imageType, outDir.resolve(filename).toFile());
                    }
                }
                Path zipOutput = task.resolve(baseName(file.getOriginalFilename()) + "-images.zip");
                zipDirectoryToDisk(outDir, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult imageToOfd(MultipartFile file, double ppm) throws Exception {
        return withConversionSlot(() -> {
            double safePpm = clamp(ppm, 4, 40);
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".png", ".jpg", ".jpeg", ".bmp");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
                try (ImageConverter converter = new ImageConverter(output)) {
                    converter.setPPM(safePpm);
                    converter.convert(input);
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult imagesToOfd(MultipartFile[] files, double ppm) throws Exception {
        return withConversionSlot(() -> {
            if (files == null || files.length == 0) {
                throw new IllegalArgumentException("请选择至少一张图片");
            }
            double safePpm = clamp(ppm, 4, 40);
            Path task = createTaskDir();
            try {
                Path output = task.resolve("images-to-ofd.ofd");
                try (ImageConverter converter = new ImageConverter(output)) {
                    converter.setPPM(safePpm);
                    int index = 1;
                    for (MultipartFile file : files) {
                        Path input = saveUpload(file, task.resolve("img-" + index++), ".png", ".jpg", ".jpeg", ".bmp");
                        converter.convert(input);
                    }
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult textToOfd(MultipartFile file, double fontSize) throws Exception {
        return withConversionSlot(() -> {
            double safeFontSize = clamp(fontSize, 8, 48);
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".txt");
                Path output = task.resolve(baseName(file.getOriginalFilename()) + ".ofd");
                try (TextConverter converter = new TextConverter(output)) {
                    converter.setFontSize(safeFontSize);
                    converter.convert(input);
                }
                ensureOutput(output);
                return new ConversionResult(output.getFileName().toString(), output, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult batchOfdToPdf(MultipartFile[] files, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            validateBatch(files);
            Path task = createTaskDir();
            try {
                Path outDir = task.resolve("batch-pdf");
                Files.createDirectories(outDir);
                int[] indexes = parsePageRange(pageRange);
                int i = 1;
                for (MultipartFile file : files) {
                    Path inputDir = Files.createDirectories(task.resolve("input-" + i++));
                    Path input = saveUpload(file, inputDir, ".ofd");
                    Path output = outDir.resolve(baseName(file.getOriginalFilename()) + ".pdf");
                    try (PDFExporterPDFBox exporter = new PDFExporterPDFBox(input, output)) {
                        exporter.export(indexes);
                    }
                    ensureOutput(output);
                }
                Path zipOutput = task.resolve("batch-ofd-to-pdf.zip");
                zipDirectoryToDisk(outDir, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult batchOfdToImages(MultipartFile[] files, String type, double ppm, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            validateBatch(files);
            String imageType = normalizeImageType(type, true);
            double safePpm = clamp(ppm, 4, 40);
            Path task = createTaskDir();
            try {
                Path outRoot = task.resolve("batch-ofd-images");
                Files.createDirectories(outRoot);
                int[] indexes = parsePageRange(pageRange);
                int i = 1;
                for (MultipartFile file : files) {
                    Path inputDir = Files.createDirectories(task.resolve("input-" + i));
                    Path input = saveUpload(file, inputDir, ".ofd");
                    Path outDir = Files.createDirectories(outRoot.resolve(String.format(Locale.ROOT, "%03d-%s", i, baseName(file.getOriginalFilename()))));
                    try (ImageExporter exporter = new ImageExporter(input, outDir, imageType, safePpm)) {
                        exporter.export(indexes);
                    }
                    i++;
                }
                Path zipOutput = task.resolve("batch-ofd-to-images.zip");
                zipDirectoryRecursiveToDisk(outRoot, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public ConversionResult batchPdfToImages(MultipartFile[] files, String type, float dpi, String pageRange) throws Exception {
        return withConversionSlot(() -> {
            validateBatch(files);
            String imageType = normalizeImageType(type, false);
            float safeDpi = (float) clamp(dpi, 72, 300);
            Path task = createTaskDir();
            try {
                Path outRoot = task.resolve("batch-pdf-images");
                Files.createDirectories(outRoot);
                int docNo = 1;
                for (MultipartFile file : files) {
                    Path inputDir = Files.createDirectories(task.resolve("input-" + docNo));
                    Path input = saveUpload(file, inputDir, ".pdf");
                    Path outDir = Files.createDirectories(outRoot.resolve(String.format(Locale.ROOT, "%03d-%s", docNo, baseName(file.getOriginalFilename()))));
                    try (PDDocument document = PDDocument.load(input.toFile())) {
                        PDFRenderer renderer = new PDFRenderer(document);
                        int[] indexes = parsePageRange(pageRange, document.getNumberOfPages());
                        int[] pages = indexes == null ? allIndexes(document.getNumberOfPages()) : indexes;
                        int pageNo = 1;
                        for (int pageIndex : pages) {
                            BufferedImage image = renderer.renderImageWithDPI(pageIndex, safeDpi, ImageType.RGB);
                            String filename = String.format(Locale.ROOT, "page-%04d.%s", pageNo++, imageType);
                            ImageIO.write(image, imageType, outDir.resolve(filename).toFile());
                        }
                    }
                    docNo++;
                }
                Path zipOutput = task.resolve("batch-pdf-to-images.zip");
                zipDirectoryRecursiveToDisk(outRoot, zipOutput);
                return new ConversionResult(zipOutput.getFileName().toString(), zipOutput, task);
            } catch (Exception e) {
                cleanup(task);
                throw e;
            }
        });
    }

    public Map<String, Object> ofdInfo(MultipartFile file) throws Exception {
        return withConversionSlot(() -> {
            Path task = createTaskDir();
            try {
                Path input = saveUpload(file, task, ".ofd");
                try (OFDReader reader = new OFDReader(input)) {
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("success", true);
                    data.put("filename", file.getOriginalFilename());
                    data.put("safeFilename", input.getFileName().toString());
                    data.put("size", Files.size(input));
                    data.put("sha256", sha256(input));
                    data.put("pages", reader.getNumberOfPages());
                    data.put("hasSignature", reader.hasSignature());
                    data.put("attachments", attachments(reader));
                    data.put("pageSizes", pageSizes(reader));
                    data.put("textExtractable", quickTextExtractable(input));
                    return data;
                }
            } finally {
                cleanup(task);
            }
        });
    }

    public Map<String, Object> capabilities() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("service", "ofd-converter-service");
        data.put("implemented", list(
                "OFD 转 PDF：支持整文和 pageRange",
                "PDF 转 OFD：支持 pageRange、复制附件/书签开关、UUPMM",
                "OFD 转图片：支持 PNG/JPG/BMP、PPM、pageRange",
                "PDF 转图片：支持 PNG/JPG、DPI、pageRange",
                "OFD 转 HTML：支持官方 HTMLExporter 标准模式和图片预览模式",
                "OFD 转 SVG：支持 PPM、pageRange",
                "OFD 转文本：支持 pageRange",
                "单图转 OFD、多图转多页 OFD、文本转 OFD",
                "批量 OFD 转 PDF、批量 OFD 转图片、批量 PDF 转图片",
                "OFD 信息读取：页数、页面尺寸、附件列表、签名标记、SHA-256、文本可提取性"
        ));
        data.put("planned", list(
                "OFD 合并、拆分、裁剪、页面重组：建议引入 ofdrw-tool 后实现",
                "签章详情、验签、签名清理：建议引入 ofdrw-sign/reader 深度能力后实现",
                "文档保护、加密、完整性校验：建议结合 ofdrw-crypto 与实际证书体系设计",
                "OCR 兜底：图片型 OFD 转图片后调用 OCR 服务",
                "异步任务、历史记录、结果保留策略：建议第二阶段平台化建设"
        ));
        return data;
    }

    private <T> T withConversionSlot(ConversionTask<T> task) throws Exception {
        if (!conversionSlots.tryAcquire()) {
            throw new TooManyConversionsException("当前转换任务繁忙，最多同时转换 "
                    + maxConcurrentConversions + " 个文件，请稍后重试");
        }
        try {
            return task.run();
        } finally {
            conversionSlots.release();
        }
    }

    private interface ConversionTask<T> {
        T run() throws Exception;
    }

    private Path createTaskDir() throws IOException {
        return Files.createDirectories(workDir.resolve(UUID.randomUUID().toString().replace("-", "")));
    }

    private Path saveUpload(MultipartFile file, Path task, String... expectedSuffixes) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要转换的文件");
        }
        Files.createDirectories(task);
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

    private void validateBatch(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请选择至少一个文件");
        }
        if (files.length > 50) {
            throw new IllegalArgumentException("单次批量最多支持 50 个文件");
        }
    }

    private void zipDirectoryToDisk(Path dir, Path zipOutput) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(zipOutput))) {
            try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
                stream.filter(Files::isRegularFile)
                        .sorted()
                        .forEach(path -> addToZip(zip, path, path.getFileName().toString()));
            }
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        ensureOutput(zipOutput);
    }

    private void zipDirectoryRecursiveToDisk(Path dir, Path zipOutput) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(zipOutput))) {
            try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
                stream.filter(Files::isRegularFile)
                        .sorted()
                        .forEach(path -> addToZip(zip, path, dir.relativize(path).toString().replace('\\', '/')));
            }
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        ensureOutput(zipOutput);
    }

    private void addToZip(ZipOutputStream zip, Path path, String entryName) {
        try {
            zip.putNextEntry(new ZipEntry(entryName));
            Files.copy(path, zip);
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    private boolean quickTextExtractable(Path input) {
        Path temp = input.getParent().resolve("_quick_text_check.txt");
        try (TextExporter exporter = new TextExporter(input, temp)) {
            exporter.export(0);
        } catch (Exception e) {
            return false;
        }
        try {
            return Files.exists(temp) && Files.size(temp) > 0;
        } catch (IOException e) {
            return false;
        }
    }

    private void ensureOutput(Path output) throws IOException {
        if (!Files.exists(output) || Files.size(output) <= 0) {
            throw new IOException("转换失败，输出文件为空");
        }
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

    private String normalizeImageType(String type, boolean allowBmp) {
        String value = type == null ? "png" : type.toLowerCase(Locale.ROOT).trim();
        if ("jpeg".equals(value)) {
            return "jpg";
        }
        if ("bpm".equals(value)) {
            value = "bmp";
        }
        if (!"png".equals(value) && !"jpg".equals(value) && !(allowBmp && "bmp".equals(value))) {
            throw new IllegalArgumentException(allowBmp ? "图片格式只支持 png、jpg 或 bmp" : "图片格式只支持 png 或 jpg");
        }
        return value;
    }

    private int[] parsePageRange(String pageRange) {
        return parsePageRange(pageRange, null);
    }

    private int[] parsePageRange(String pageRange, Integer totalPages) {
        if (pageRange == null || pageRange.trim().isEmpty() || "all".equalsIgnoreCase(pageRange.trim())) {
            return null;
        }
        List<Integer> indexes = new ArrayList<>();
        String[] parts = pageRange.split(",");
        for (String raw : parts) {
            String part = raw.trim();
            if (part.isEmpty()) {
                continue;
            }
            if (part.contains("-")) {
                String[] range = part.split("-", 2);
                int start = parsePositiveInt(range[0].trim(), "页码范围起始值");
                int end = parsePositiveInt(range[1].trim(), "页码范围结束值");
                if (end < start) {
                    throw new IllegalArgumentException("页码范围结束值不能小于起始值：" + part);
                }
                for (int page = start; page <= end; page++) {
                    indexes.add(validatePage(page, totalPages) - 1);
                }
            } else {
                int page = parsePositiveInt(part, "页码");
                indexes.add(validatePage(page, totalPages) - 1);
            }
        }
        if (indexes.isEmpty()) {
            return null;
        }
        int[] result = new int[indexes.size()];
        for (int i = 0; i < indexes.size(); i++) {
            result[i] = indexes.get(i);
        }
        return result;
    }

    private int parsePositiveInt(String value, String name) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) {
                throw new NumberFormatException("not positive");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + "必须是正整数");
        }
    }

    private int validatePage(int page, Integer totalPages) {
        if (totalPages != null && page > totalPages) {
            throw new IllegalArgumentException("页码超出范围，当前文档共 " + totalPages + " 页");
        }
        return page;
    }

    private int[] allIndexes(int total) {
        int[] pages = new int[total];
        for (int i = 0; i < total; i++) {
            pages[i] = i;
        }
        return pages;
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
        value = value.replaceAll("[\\r\\n\\t]", "_");
        value = value.replaceAll("[\\\\/:*?\"<>|]", "_");
        value = value.replaceAll("\\s+", " ").trim();
        if (value.equals(".") || value.equals("..")) {
            value = "input";
        }
        return value.isEmpty() ? "input" : value;
    }

    private String baseName(String filename) {
        String safe = safeFilename(filename);
        int dot = safe.lastIndexOf('.');
        return dot > 0 ? safe.substring(0, dot) : safe;
    }

    private String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) != -1) {
                digest.update(buffer, 0, len);
            }
        }
        byte[] bytes = digest.digest();
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(String.format(Locale.ROOT, "%02x", b));
        }
        return hex.toString();
    }

    private List<String> list(String... items) {
        List<String> result = new ArrayList<>();
        for (String item : items) {
            result.add(item);
        }
        return result;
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
                        } catch (IOException e) {
                            // ignored
                        }
                    });
        } catch (IOException ignored) {
        }
    }
}
