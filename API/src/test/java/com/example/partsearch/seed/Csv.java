package com.example.partsearch.seed;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** A small CSV reader for the tests: a header row, quoted fields, doubled quotes. */
final class Csv {

	private Csv() {
	}

	/** Reads a generated file as text: plain, or the gzipped file next to it. */
	static String readText(Path dir, String file) throws IOException {
		Path plain = dir.resolve(file);
		if (Files.exists(plain)) {
			return Files.readString(plain);
		}
		try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(dir.resolve(file + ".gz")))) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	static List<Map<String, String>> read(String text) {
		List<List<String>> rows = new ArrayList<>();
		List<String> row = new ArrayList<>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
					cell.append('"');
					i++;
				}
				else if (c == '"') {
					quoted = false;
				}
				else {
					cell.append(c);
				}
			}
			else if (c == '"') {
				quoted = true;
			}
			else if (c == ',') {
				row.add(cell.toString());
				cell.setLength(0);
			}
			else if (c == '\n') {
				row.add(cell.toString());
				cell.setLength(0);
				rows.add(row);
				row = new ArrayList<>();
			}
			else {
				cell.append(c);
			}
		}
		List<String> header = rows.get(0);
		List<Map<String, String>> result = new ArrayList<>();
		for (List<String> r : rows.subList(1, rows.size())) {
			Map<String, String> map = new LinkedHashMap<>();
			for (int i = 0; i < header.size(); i++) {
				map.put(header.get(i), r.get(i));
			}
			result.add(map);
		}
		return result;
	}

}
