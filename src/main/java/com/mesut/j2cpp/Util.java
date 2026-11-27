package com.mesut.j2cpp;

import com.mesut.j2cpp.ast.CHeader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class Util {
    static List<String> keywords = new ArrayList<>();

    static {
        try {
            InputStream is = Util.class.getResource("/keywords").openStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String s;
            while ((s = reader.readLine()) != null) {
                keywords.add(s);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static boolean isKeyword(String str) {
        return keywords.contains(str);
    }

    public static void writeHeader(CHeader header, Path dir) throws IOException {
        writeText(Paths.get(dir.toString(), header.path), header.toString());
    }

    //single file writer for generated sources/headers
    public static void writeText(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public static String read(InputStream is) throws IOException {
        //readAllBytes keeps multi-byte UTF-8 sequences intact; decoding each
        //1024-byte chunk separately can split a character
        return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }


    public static String trimSuffix(String str, String suffix) {
        if (str.endsWith(suffix)) {
            return str.substring(0, str.length() - suffix.length());
        }
        return str;
    }
}
