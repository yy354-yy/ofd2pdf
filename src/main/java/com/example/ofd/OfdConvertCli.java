package com.example.ofd;

import org.ofdrw.converter.ConvertHelper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * OFD 转 PDF 命令行工具。
 *
 * 使用方式：
 * java -Djava.awt.headless=true -jar ofd-converter-cli.jar --input a.ofd --output a.pdf --font-dir ./fonts
 */
public class OfdConvertCli {

    public static void main(String[] args) {
        long start = System.currentTimeMillis();

        try {
            String input = null;
            String output = null;
            String fontDir = null;

            for (int i = 0; i < args.length; i++) {
                if ("--input".equals(args[i]) && i + 1 < args.length) {
                    input = args[++i];
                } else if ("--output".equals(args[i]) && i + 1 < args.length) {
                    output = args[++i];
                } else if ("--font-dir".equals(args[i]) && i + 1 < args.length) {
                    fontDir = args[++i];
                }
            }

            if (input == null || input.trim().isEmpty()) {
                fail("参数错误：缺少 --input");
                return;
            }
            if (output == null || output.trim().isEmpty()) {
                fail("参数错误：缺少 --output");
                return;
            }

            Path src = Paths.get(input).toAbsolutePath();
            Path dst = Paths.get(output).toAbsolutePath();

            if (!Files.exists(src)) {
                fail("输入文件不存在：" + src);
                return;
            }
            if (!src.toString().toLowerCase().endsWith(".ofd")) {
                fail("只支持 .ofd 文件：" + src);
                return;
            }
            if (Files.size(src) <= 0) {
                fail("输入文件为空：" + src);
                return;
            }
            if (dst.getParent() != null) {
                Files.createDirectories(dst.getParent());
            }

            // OFDRW 实际转换核心。
            // fontDir 参数暂时保留给 Python 服务配置和后续扩展；字体建议优先安装到系统字体目录。
            ConvertHelper.toPdf(src, dst);

            if (!Files.exists(dst) || Files.size(dst) <= 0) {
                fail("转换后 PDF 文件为空：" + dst);
                return;
            }

            long cost = System.currentTimeMillis() - start;
            String json = "{"
                    + "\"success\":true,"
                    + "\"engine\":\"ofdrw\","
                    + "\"input\":\"" + escape(src.toString()) + "\","
                    + "\"output\":\"" + escape(dst.toString()) + "\","
                    + "\"font_dir\":\"" + escape(fontDir == null ? "" : fontDir) + "\","
                    + "\"pdf_size\":" + Files.size(dst) + ","
                    + "\"cost_ms\":" + cost
                    + "}";
            System.out.println(json);
            System.exit(0);
        } catch (Throwable e) {
            e.printStackTrace(System.err);
            fail(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static void fail(String message) {
        System.err.println("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
        System.exit(2);
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
