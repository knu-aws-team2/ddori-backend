package com.knuawsteam2.backend.global.retrieval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** classpath:action-guides 의 행동요령 마크다운 원문을 제목 단위 조각으로 읽는다. */
public final class ActionGuideLoader {

    private ActionGuideLoader() {}

    public static List<ActionGuideSection> loadFromClasspath() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath:action-guides/*.md");
            List<Resource> files = Arrays.stream(resources)
                    .filter(r -> r.getFilename() != null && !"README.md".equals(r.getFilename()))
                    .sorted(Comparator.comparing(Resource::getFilename))
                    .toList();
            if (files.isEmpty()) {
                throw new IllegalStateException("classpath:action-guides 에 행동요령 원문이 없다.");
            }
            List<ActionGuideSection> all = new ArrayList<>();
            for (Resource r : files) {
                String markdown = new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                all.addAll(parse(r.getFilename(), markdown));
            }
            return List.copyOf(all);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<ActionGuideSection> parse(String fileName, String markdown) {
        List<String> lines = new ArrayList<>(Arrays.asList(markdown.replace("\r\n", "\n").split("\n", -1)));
        String title = null;
        String sourceUrl = null;
        if (!lines.isEmpty() && lines.get(0).trim().equals("---")) {
            int end = -1;
            for (int i = 1; i < lines.size(); i++) {
                if (lines.get(i).trim().equals("---")) {
                    end = i;
                    break;
                }
            }
            if (end > 0) {
                for (String line : lines.subList(1, end)) {
                    if (line.startsWith("title:")) {
                        title = line.substring("title:".length()).trim();
                    } else if (line.startsWith("source_url:")) {
                        sourceUrl = line.substring("source_url:".length()).trim();
                    }
                }
                lines = lines.subList(end + 1, lines.size());
            }
        }

        String marker = lines.stream().anyMatch(l -> l.startsWith("## ")) ? "## " : "#### ";
        List<ActionGuideSection> result = new ArrayList<>();
        String heading = null;
        List<String> body = new ArrayList<>();
        for (String line : lines) {
            if (line.startsWith(marker)) {
                addSection(result, fileName, title, sourceUrl, heading, body);
                heading = line.substring(marker.length()).trim();
                body = new ArrayList<>();
                body.add(line);
            } else if (heading != null) {
                body.add(line);
            }
        }
        addSection(result, fileName, title, sourceUrl, heading, body);
        return result;
    }

    private static void addSection(List<ActionGuideSection> out, String fileName, String title,
            String sourceUrl, String heading, List<String> body) {
        if (heading == null) {
            return;
        }
        String content = String.join("\n", body.subList(1, body.size())).trim();
        if (content.isEmpty()) {
            return;
        }
        out.add(new ActionGuideSection(fileName, title, sourceUrl, heading, String.join("\n", body).trim()));
    }
}
