package com.example.ofd.web;

import com.example.ofd.service.ConversionResult;
import com.example.ofd.service.ConversionService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class ConvertController {

    private final ConversionService conversionService;

    public ConvertController(ConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @GetMapping("/api/v1/health")
    public Map<String, Object> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("service", "ofd-converter-java-service");
        data.put("java", System.getProperty("java.version"));
        data.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        return data;
    }

    @PostMapping("/api/v1/convert/ofd-to-pdf")
    public ResponseEntity<byte[]> ofdToPdf(@RequestParam("file") MultipartFile file) throws Exception {
        return download(conversionService.ofdToPdf(file), MediaType.APPLICATION_PDF);
    }

    @PostMapping("/api/v1/convert/pdf-to-ofd")
    public ResponseEntity<byte[]> pdfToOfd(@RequestParam("file") MultipartFile file) throws Exception {
        return download(conversionService.pdfToOfd(file), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping("/api/v1/convert/ofd-to-images")
    public ResponseEntity<byte[]> ofdToImages(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm) throws Exception {
        return download(conversionService.ofdToImages(file, type, ppm), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping("/api/v1/convert/ofd-to-html")
    public ResponseEntity<byte[]> ofdToHtml(@RequestParam("file") MultipartFile file) throws Exception {
        return download(conversionService.ofdToHtml(file), MediaType.TEXT_HTML);
    }

    @PostMapping("/api/v1/convert/ofd-to-svg")
    public ResponseEntity<byte[]> ofdToSvg(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm) throws Exception {
        return download(conversionService.ofdToSvg(file, ppm), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping("/api/v1/convert/ofd-to-text")
    public ResponseEntity<byte[]> ofdToText(@RequestParam("file") MultipartFile file) throws Exception {
        return download(conversionService.ofdToText(file), MediaType.TEXT_PLAIN);
    }

    @PostMapping("/api/v1/convert/pdf-to-images")
    public ResponseEntity<byte[]> pdfToImages(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", defaultValue = "png") String type,
            @RequestParam(value = "dpi", defaultValue = "160") float dpi) throws Exception {
        return download(conversionService.pdfToImages(file, type, dpi), MediaType.parseMediaType("application/zip"));
    }

    @PostMapping("/api/v1/convert/image-to-ofd")
    public ResponseEntity<byte[]> imageToOfd(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ppm", defaultValue = "15") double ppm) throws Exception {
        return download(conversionService.imageToOfd(file, ppm), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping("/api/v1/convert/text-to-ofd")
    public ResponseEntity<byte[]> textToOfd(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "fontSize", defaultValue = "12") double fontSize) throws Exception {
        return download(conversionService.textToOfd(file, fontSize), MediaType.APPLICATION_OCTET_STREAM);
    }

    @PostMapping("/api/v1/ofd/info")
    public Map<String, Object> ofdInfo(@RequestParam("file") MultipartFile file) throws Exception {
        return conversionService.ofdInfo(file);
    }

    private ResponseEntity<byte[]> download(ConversionResult result, MediaType mediaType) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.getFilename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(result.getBytes().length)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(result.getBytes());
    }
}
