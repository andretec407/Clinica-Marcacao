package br.com.nassautickets.report;

import br.com.nassautickets.common.Rows;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Relatórios das senhas (summary, tickets, audit) e do fluxo clínico (clinic). */
@Service
public class ReportService {
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");

    private final JdbcTemplate jdbc;

    public ReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> summary(String period) {
        LocalDate today = LocalDate.now(RECIFE);
        LocalDate from = "month".equals(period) ? today.withDayOfMonth(1) : today;

        Map<String, Object> totals = jdbc.queryForMap(
                "SELECT COUNT(*) AS emitted, COALESCE(SUM(status='ATENDIDA'),0) AS attended, "
                        + "COALESCE(SUM(status='NAO_COMPARECEU'),0) AS abandoned, "
                        + "COALESCE(ROUND(AVG(TIMESTAMPDIFF(SECOND,started_at,finished_at))/60,2),0) AS average_minutes "
                        + "FROM tickets WHERE issue_date BETWEEN ? AND ?", from, today);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT type, COUNT(*) AS emitted, COALESCE(SUM(status='ATENDIDA'),0) AS attended "
                        + "FROM tickets WHERE issue_date BETWEEN ? AND ? GROUP BY type", from, today);

        Map<String, Object> byType = new LinkedHashMap<>();
        for (String type : List.of("SP", "SE", "SG")) {
            byType.put(type, pair(0, 0));
        }
        for (Map<String, Object> row : rows) {
            byType.put(String.valueOf(row.get("type")), pair(Rows.number(row.get("emitted")), Rows.number(row.get("attended"))));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("emitted", Rows.number(totals.get("emitted")));
        result.put("attended", Rows.number(totals.get("attended")));
        result.put("abandoned", Rows.number(totals.get("abandoned")));
        result.put("average_minutes", decimal(totals.get("average_minutes")));
        result.put("by_type", byType);
        return result;
    }

    public List<Map<String, Object>> tickets() {
        return Rows.clean(jdbc.queryForList(
                "SELECT id,number,type,status,issued_at,started_at,finished_at,counter "
                        + "FROM tickets ORDER BY issued_at DESC LIMIT 500"));
    }

    /** Uma linha por senha, com a atividade mais recente de cada uma. */
    public List<Map<String, Object>> audit() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT a.counter, a.action, t.number AS ticket_number, u.name AS attendant_name, "
                        + "t.first_call_at, t.second_call_at, t.started_at, t.finished_at "
                        + "FROM audit_events a LEFT JOIN tickets t ON t.id=a.ticket_id "
                        + "LEFT JOIN users u ON u.id=a.actor_user_id "
                        + "WHERE a.action IN ('CHAMADA','CHAMADA_NOVAMENTE','INICIO_ATENDIMENTO','FINALIZACAO_ATENDIMENTO','NAO_COMPARECEU') "
                        + "ORDER BY a.occurred_at DESC LIMIT 500");
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Object number = row.get("ticket_number");
            if (number == null || grouped.containsKey(String.valueOf(number))) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", number);
            item.put("ticket_number", number);
            item.put("counter", row.get("counter"));
            item.put("attendant_name", row.get("attendant_name"));
            item.put("first_call_at", row.get("first_call_at"));
            item.put("second_call_at", row.get("second_call_at"));
            item.put("started_at", row.get("started_at"));
            item.put("finished_at", row.get("finished_at"));
            grouped.put(String.valueOf(number), Rows.clean(item));
        }
        return List.copyOf(grouped.values());
    }

    /** Indicadores do fluxo clínico (agendamentos) do dia ou do mês corrente. */
    public Map<String, Object> clinic(String period) {
        LocalDate today = LocalDate.now(RECIFE);
        LocalDateTime start = ("month".equals(period) ? today.withDayOfMonth(1) : today).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        LocalDateTime dayStart = today.atStartOfDay();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", count("SELECT COUNT(*) FROM appointments WHERE created_at>=? AND created_at<?", start, end));
        result.put("completed", count("SELECT COUNT(*) FROM appointments WHERE status='CONCLUIDO' AND finished_at>=? AND finished_at<?", start, end));
        result.put("no_show", count("SELECT COUNT(*) FROM appointments WHERE status='FALTOU' AND updated_at>=? AND updated_at<?", start, end));
        result.put("cancelled", count("SELECT COUNT(*) FROM appointments WHERE status='CANCELADO' AND updated_at>=? AND updated_at<?", start, end));
        result.put("exams_completed", count("SELECT COALESCE(SUM(JSON_LENGTH(exams)),0) FROM appointments "
                + "WHERE status='CONCLUIDO' AND finished_at>=? AND finished_at<?", start, end));
        result.put("average_wait_minutes", average("TIMESTAMPDIFF(MINUTE,arrived_at,started_at)",
                "status IN ('ATENDIMENTO_FINALIZADO','CONCLUIDO') AND finished_at>=? AND finished_at<?", start, end));
        result.put("average_service_minutes", average("TIMESTAMPDIFF(MINUTE,started_at,finished_at)",
                "status IN ('ATENDIMENTO_FINALIZADO','CONCLUIDO') AND finished_at>=? AND finished_at<?", start, end));
        result.put("average_stay_minutes", average("TIMESTAMPDIFF(MINUTE,arrived_at,exited_at)",
                "status='CONCLUIDO' AND finished_at>=? AND finished_at<?", start, end));

        Map<String, Object> flow = new LinkedHashMap<>();
        flow.put("arrived", count("SELECT COUNT(*) FROM appointments WHERE arrived_at>=? AND arrived_at<?", dayStart, end));
        flow.put("waiting", count("SELECT COUNT(*) FROM appointments WHERE status='NA_ESPERA'"));
        flow.put("in_service", count("SELECT COUNT(*) FROM appointments WHERE status IN ('CHAMADO','EM_ATENDIMENTO')"));
        flow.put("in_collection", count("SELECT COUNT(*) FROM appointments WHERE status='EM_COLETA'"));
        flow.put("exited", count("SELECT COUNT(*) FROM appointments WHERE status='CONCLUIDO' AND exited_at>=? AND exited_at<?", dayStart, end));
        result.put("current_flow", flow);

        result.put("by_attendant", Rows.clean(jdbc.queryForList(
                "SELECT u.name AS name, COUNT(a.id) AS completed FROM appointments a "
                        + "JOIN users u ON u.id=a.attendant_id "
                        + "WHERE a.status='CONCLUIDO' AND a.finished_at>=? AND a.finished_at<? "
                        + "GROUP BY u.id, u.name ORDER BY completed DESC", start, end)));
        return result;
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    // "expression" e "where" são textos fixos deste arquivo; só as datas entram como parâmetros.
    private double average(String expression, String where, Object... args) {
        Double value = jdbc.queryForObject("SELECT AVG(" + expression + ") FROM appointments WHERE " + where,
                Double.class, args);
        return value == null ? 0.0 : Math.round(value * 10.0) / 10.0;
    }

    private static Map<String, Object> pair(long emitted, long attended) {
        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put("emitted", emitted);
        pair.put("attended", attended);
        return pair;
    }

    private static double decimal(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0.0;
    }
}
