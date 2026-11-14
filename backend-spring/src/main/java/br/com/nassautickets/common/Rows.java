package br.com.nassautickets.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ajusta as linhas do banco para o JSON que o front-end espera (datas em texto, números simples). */
public final class Rows {
    private static final ObjectMapper JSON = new ObjectMapper();

    private Rows() {
    }

    public static Map<String, Object> clean(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            result.put(entry.getKey(), convert(entry.getValue()));
        }
        return result;
    }

    public static List<Map<String, Object>> clean(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            result.add(clean(row));
        }
        return result;
    }

    /** Linha de agendamento: além de limpar, transforma a coluna JSON "exams" em lista. */
    public static Map<String, Object> appointment(Map<String, Object> row) {
        Map<String, Object> result = clean(row);
        result.put("exams", parseExams(row.get("exams")));
        return result;
    }

    public static List<String> parseExams(Object raw) {
        if (raw instanceof List<?> list) {
            List<String> exams = new ArrayList<>();
            for (Object item : list) {
                exams.add(String.valueOf(item));
            }
            return exams;
        }
        if (raw == null) {
            return new ArrayList<>();
        }
        try {
            return JSON.readValue(raw.toString(), new TypeReference<List<String>>() { });
        } catch (JsonProcessingException e) {
            return new ArrayList<>();
        }
    }

    public static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static long number(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static Object convert(Object value) {
        if (value instanceof Timestamp stamp) {
            return stamp.toLocalDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof Time time) {
            return time.toLocalTime().format(DateTimeFormatter.ISO_LOCAL_TIME);
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.scale() <= 0 ? (Object) decimal.longValue() : (Object) decimal.doubleValue();
        }
        return value;
    }
}
