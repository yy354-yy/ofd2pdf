package com.example.ofd.web;

import com.example.ofd.service.ConversionResult;
import com.example.ofd.service.ConversionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@Tag(name = "OFD 文档转换服务", description = "基于 OFDRW 的 OFD/PDF/图片/HTML/SVG/TXT 转换与文档信息读取接口")
public class ConvertController {

    private final ConversionService conversionService;

    public ConvertController(ConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @GetMapping("/api/v1/health")
    @Operation(summary = "健康检查")
    public Map<String, Object> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("service", "ofd-converter-java-service");
        data.put("java", System.getProperty("java.version"));
        data.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        return data;
    }

    @GetMapping("/api/v1/capabilities")
    @Operation(summary = "查看当前服务能力覆盖")
    public Map<String, Object> capabilities() {
        return conversionService.capabilities();
    }

    @PostMapping(value = "/api/v1/convert/ofd-to-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 转 PDF",
            description = "支持 pageRange，例如 all、1、1-3、1,3,5、3,1,2。页码参数为用户可读的 1 起始页码。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilePageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> ofdToPdf(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "页码范围：all、1、1-3、1,3,5、3,1,2")
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.ofdToPdf(file, pageRange), MediaType.APPLICATION_PDF);
    }

    @PostMapping(value = "/api/v1/convert/pdf-to-ofd", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "PDF 转 OFD",
            description = "支持页码范围、复制附件、复制书签和 UUPMM 参数。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = PdfToOfdRequest.class))))
    public ResponseEntity<StreamingResponseBody> pdfToOfd(
            @Parameter(description = "PDF 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange,
            @RequestParam(value = "copyAttachments", defaultValue = "true") boolean copyAttachments,
            @RequestParam(value = "copyBookmarks", defaultValue = "true") boolean copyBookmarks,
            @RequestParam(value = "uupmm", defaultValue = "0") double uupmm) throws Exception {
        return stream(conversionService.pdfToOfd(file, pageRange, copyAttachments, copyBookmarks, uupmm), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping(value = "/api/v1/convert/ofd-to-images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 转图片 ZIP",
            description = "支持 png、jpg、bmp，支持 ppm 和 pageRange。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FileTypePpmPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> ofdToImages(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.ofdToImages(file, type, ppm, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/convert/ofd-to-html", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 转 HTML",
            description = "mode=standard 使用 OFDRW HTMLExporter；mode=image 使用图片内嵌版 HTML，兼容性更强但文本不可复制。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FileModePageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> ofdToHtml(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "mode", defaultValue = "standard") String mode,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.ofdToHtml(file, mode, pageRange), MediaType.TEXT_HTML);
    }

    @PostMapping(value = "/api/v1/convert/ofd-to-svg", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 转 SVG ZIP",
            description = "支持 ppm 和 pageRange。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilePpmPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> ofdToSvg(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.ofdToSvg(file, ppm, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/convert/ofd-to-text", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 转 TXT",
            description = "支持 pageRange。图片型 OFD 可能无法直接提取文字。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilePageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> ofdToText(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.ofdToText(file, pageRange), MediaType.TEXT_PLAIN);
    }

    @PostMapping(value = "/api/v1/convert/pdf-to-images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "PDF 转图片 ZIP",
            description = "支持 png、jpg，支持 dpi 和 pageRange。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FileTypeDpiPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> pdfToImages(
            @Parameter(description = "PDF 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "dpi", defaultValue = "160") float dpi,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.pdfToImages(file, type, dpi, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/convert/image-to-ofd", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "单张图片转 OFD",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilePpmRequest.class))))
    public ResponseEntity<StreamingResponseBody> imageToOfd(
            @Parameter(description = "图片文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm) throws Exception {
        return stream(conversionService.imageToOfd(file, ppm), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping(value = "/api/v1/convert/images-to-ofd", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "多张图片转多页 OFD",
            description = "按上传顺序生成多页 OFD。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilesPpmRequest.class))))
    public ResponseEntity<StreamingResponseBody> imagesToOfd(
            @Parameter(description = "图片文件列表", array = @ArraySchema(schema = @Schema(type = "string", format = "binary")))
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm) throws Exception {
        return stream(conversionService.imagesToOfd(files, ppm), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping(value = "/api/v1/convert/text-to-ofd", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "TXT 转 OFD",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FileFontSizeRequest.class))))
    public ResponseEntity<StreamingResponseBody> textToOfd(
            @Parameter(description = "TXT 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "fontSize", defaultValue = "12") double fontSize) throws Exception {
        return stream(conversionService.textToOfd(file, fontSize), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping(value = "/api/v1/batch/ofd-to-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "批量 OFD 转 PDF ZIP",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilesPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> batchOfdToPdf(
            @Parameter(description = "OFD 文件列表", array = @ArraySchema(schema = @Schema(type = "string", format = "binary")))
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.batchOfdToPdf(files, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/batch/ofd-to-images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "批量 OFD 转图片 ZIP",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilesTypePpmPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> batchOfdToImages(
            @Parameter(description = "OFD 文件列表", array = @ArraySchema(schema = @Schema(type = "string", format = "binary")))
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.batchOfdToImages(files, type, ppm, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/batch/pdf-to-images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "批量 PDF 转图片 ZIP",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FilesTypeDpiPageRangeRequest.class))))
    public ResponseEntity<StreamingResponseBody> batchPdfToImages(
            @Parameter(description = "PDF 文件列表", array = @ArraySchema(schema = @Schema(type = "string", format = "binary")))
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "dpi", defaultValue = "160") float dpi,
            @RequestParam(value = "pageRange", defaultValue = "all") String pageRange) throws Exception {
        return stream(conversionService.batchPdfToImages(files, type, dpi, pageRange), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping(value = "/api/v1/ofd/info", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "OFD 信息读取",
            description = "返回页数、页面尺寸、签名标记、附件列表、SHA-256、文本可提取性等信息。",
            requestBody = @RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE, schema = @Schema(implementation = FileOnlyRequest.class))))
    public Map<String, Object> ofdInfo(
            @Parameter(description = "OFD 文件", schema = @Schema(type = "string", format = "binary"))
            @RequestParam("file") MultipartFile file) throws Exception {
        return conversionService.ofdInfo(file);
    }

    private ResponseEntity<StreamingResponseBody> stream(ConversionResult result, MediaType mediaType) throws Exception {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.getFilename(), StandardCharsets.UTF_8)
                .build();

        StreamingResponseBody body = outputStream -> {
            try (InputStream is = Files.newInputStream(result.getFile())) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = is.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, len);
                }
                outputStream.flush();
            } finally {
                result.cleanup();
            }
        };

        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(result.getContentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(body);
    }

    static class FileOnlyRequest {
        @Schema(type = "string", format = "binary", description = "上传文件")
        public String file;
    }

    static class FilePageRangeRequest extends FileOnlyRequest {
        @Schema(defaultValue = "all", description = "页码范围：all、1、1-3、1,3,5")
        public String pageRange;
    }

    static class PdfToOfdRequest extends FilePageRangeRequest {
        @Schema(defaultValue = "true", description = "复制附件")
        public boolean copyAttachments;
        @Schema(defaultValue = "true", description = "复制书签")
        public boolean copyBookmarks;
        @Schema(defaultValue = "0", description = "0 表示使用默认值")
        public double uupmm;
    }

    static class FileTypePpmPageRangeRequest extends FilePageRangeRequest {
        @Schema(defaultValue = "png", description = "图片格式：png、jpg、bmp")
        public String type;
        @Schema(defaultValue = "15", description = "每毫米像素数")
        public double ppm;
    }

    static class FileModePageRangeRequest extends FilePageRangeRequest {
        @Schema(defaultValue = "standard", description = "HTML 模式：standard、image")
        public String mode;
    }

    static class FilePpmPageRangeRequest extends FilePageRangeRequest {
        @Schema(defaultValue = "15", description = "每毫米像素数")
        public double ppm;
    }

    static class FileTypeDpiPageRangeRequest extends FilePageRangeRequest {
        @Schema(defaultValue = "png", description = "图片格式：png、jpg")
        public String type;
        @Schema(defaultValue = "160", description = "渲染 DPI")
        public float dpi;
    }

    static class FilePpmRequest extends FileOnlyRequest {
        @Schema(defaultValue = "15", description = "每毫米像素数")
        public double ppm;
    }

    static class FileFontSizeRequest extends FileOnlyRequest {
        @Schema(defaultValue = "12", description = "字号")
        public double fontSize;
    }

    static class FilesOnlyRequest {
        @ArraySchema(schema = @Schema(type = "string", format = "binary"), arraySchema = @Schema(description = "上传文件列表"))
        public String[] files;
    }

    static class FilesPageRangeRequest extends FilesOnlyRequest {
        @Schema(defaultValue = "all", description = "页码范围：all、1、1-3、1,3,5")
        public String pageRange;
    }

    static class FilesPpmRequest extends FilesOnlyRequest {
        @Schema(defaultValue = "15", description = "每毫米像素数")
        public double ppm;
    }

    static class FilesTypePpmPageRangeRequest extends FilesPageRangeRequest {
        @Schema(defaultValue = "png", description = "图片格式：png、jpg、bmp")
        public String type;
        @Schema(defaultValue = "15", description = "每毫米像素数")
        public double ppm;
    }

    static class FilesTypeDpiPageRangeRequest extends FilesPageRangeRequest {
        @Schema(defaultValue = "png", description = "图片格式：png、jpg")
        public String type;
        @Schema(defaultValue = "160", description = "渲染 DPI")
        public float dpi;
    }
}
