package com.group.csr;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
  private final JdbcTemplate db;
  private final PortalAccess access;
  private static final String SELECT =
      "SELECT r.*,u.display_name AS owner_name,u.company,a.display_name AS assignee_name,rv.rating"
          + " AS satisfaction_rating FROM development_request r JOIN portal_user u ON"
          + " u.id=r.owner_id LEFT JOIN portal_user a ON a.id=r.assignee_id LEFT JOIN LATERAL"
          + " (SELECT rating FROM request_review v WHERE v.request_id=r.id AND v.decision='ACCEPT'"
          + " ORDER BY round DESC LIMIT 1) rv ON TRUE";

  public RequestController(JdbcTemplate db, PortalAccess access) {
    this.db = db;
    this.access = access;
  }

  private Map<String, Object> row(ResultSet rs, int n) throws SQLException {
    Map<String, Object> m = new LinkedHashMap<>();
    for (String f : List.of("id", "title", "description", "urgency", "status", "version"))
      m.put(f, rs.getObject(f));
    m.put("completionRound", rs.getInt("completion_round"));
    m.put("satisfactionRating", rs.getObject("satisfaction_rating"));
    m.put("requestNumber", String.format("CSR-%06d", rs.getLong("id")));
    for (String[] pair :
        List.of(
            new String[] {"originalText", "original_text"},
            new String[] {"requestType", "request_type"},
            new String[] {"targetSystem", "target_system"},
            new String[] {"businessImpact", "business_impact"},
            new String[] {"desiredDate", "desired_date"},
            new String[] {"ownerName", "owner_name"},
            new String[] {"company", "company"},
            new String[] {"assigneeName", "assignee_name"})) m.put(pair[0], rs.getString(pair[1]));
    m.put("ownerId", rs.getLong("owner_id"));
    m.put("assigneeId", rs.getObject("assignee_id"));
    m.put("createdAt", rs.getObject("created_at", OffsetDateTime.class).toString());
    m.put("updatedAt", rs.getObject("updated_at", OffsetDateTime.class).toString());
    return m;
  }

  private String scope(PortalAccess.Actor a) {
    return a.admin() ? "1=1" : a.developer() ? "r.assignee_id=" + a.id() : "r.owner_id=" + a.id();
  }

  private Map<String, Object> getFor(long id, PortalAccess.Actor a) {
    return db.query(SELECT + " WHERE r.id=? AND " + scope(a), this::row, id).stream()
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "의뢰를 찾을 수 없습니다."));
  }

  private boolean editable(Map<String, Object> r, PortalAccess.Actor a) {
    return a.admin()
        || (!a.developer()
            && ((Number) r.get("ownerId")).longValue() == a.id()
            && r.get("status").equals("접수"));
  }

  private void checkVersion(int count) {
    if (count == 0)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "다른 화면에서 수정되었습니다. 새로고침 후 다시 시도해주세요.");
  }

  private void history(long id, long actor, String action, String from, String to, String note) {
    db.update(
        "INSERT INTO request_history(request_id,actor_id,action,from_status,to_status,note) VALUES"
            + " (?,?,?,?,?,?)",
        id,
        actor,
        action,
        from,
        to,
        note);
  }

  @GetMapping
  public List<Map<String, Object>> list(Authentication auth) {
    var a = access.actor(auth);
    return db.query(
        SELECT + " WHERE " + scope(a) + " ORDER BY r.created_at DESC,r.id DESC", this::row);
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable long id, Authentication auth) {
    var a = access.actor(auth);
    var r = getFor(id, a);
    r.put("canEdit", editable(r, a));
    r.put("canDelete", editable(r, a));
    r.put("canProcess", a.admin() || a.developer());
    r.put("canAssign", a.admin());
    var reviews = reviews(id);
    r.put("reviews", reviews);
    boolean accepted =
        reviews.stream()
            .anyMatch(
                v ->
                    ((Number) v.get("round")).intValue()
                            == ((Number) r.get("completionRound")).intValue()
                        && "ACCEPT".equals(v.get("decision")));
    boolean currentReviewed =
        reviews.stream()
            .anyMatch(
                v ->
                    ((Number) v.get("round")).intValue()
                        == ((Number) r.get("completionRound")).intValue());
    r.put(
        "canReview",
        a.id() == ((Number) r.get("ownerId")).longValue()
            && "완료".equals(r.get("status"))
            && !currentReviewed);
    if (accepted) r.put("canProcess", false);
    return r;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  public Map<String, Object> create(@Valid @RequestBody RequestData d, Authentication auth) {
    var a = access.actor(auth);
    access.require(a.canCreate());
    if (!"접수".equals(d.status()) || d.version() != 0)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "신규 의뢰는 접수 상태로 등록해주세요.");
    long id =
        db.queryForObject(
            "INSERT INTO"
                + " development_request(owner_id,original_text,title,request_type,target_system,description,business_impact,urgency,desired_date,status)"
                + " VALUES (?,?,?,?,?,?,?,?,?,'접수') RETURNING id",
            Long.class,
            a.id(),
            d.originalText(),
            d.title(),
            d.requestType(),
            d.targetSystem(),
            d.description(),
            d.businessImpact(),
            d.urgency(),
            d.desiredDate());
    history(id, a.id(), "CREATED", null, "접수", "의뢰 접수");
    return get(id, auth);
  }

  @PutMapping("/{id}")
  @Transactional
  public Map<String, Object> update(
      @PathVariable long id, @Valid @RequestBody RequestData d, Authentication auth) {
    var a = access.actor(auth);
    var current = getFor(id, a);
    access.require(editable(current, a));
    if (!current.get("status").equals(d.status()))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "처리 상태는 담당자 처리 메뉴에서 변경해주세요.");
    checkVersion(
        db.update(
            "UPDATE development_request SET"
                + " original_text=?,title=?,request_type=?,target_system=?,description=?,business_impact=?,urgency=?,desired_date=?,version=version+1,updated_at=CURRENT_TIMESTAMP"
                + " WHERE id=? AND version=? AND status=?",
            d.originalText(),
            d.title(),
            d.requestType(),
            d.targetSystem(),
            d.description(),
            d.businessImpact(),
            d.urgency(),
            d.desiredDate(),
            id,
            d.version(),
            current.get("status")));
    history(id, a.id(), "EDITED", d.status(), d.status(), "의뢰 내용 수정");
    return get(id, auth);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Transactional
  public void delete(@PathVariable long id, Authentication auth) {
    var a = access.actor(auth);
    var r = getFor(id, a);
    access.require(editable(r, a));
    checkVersion(
        db.update(
            "DELETE FROM development_request WHERE id=? AND version=?", id, r.get("version")));
  }

  public record Workflow(
      @NotNull @Pattern(regexp = "접수|검토중|진행중|완료|보류") String status,
      Long assigneeId,
      @NotBlank @Size(max = 2000) String note,
      @Min(0) int version) {}

  @PatchMapping("/{id}/workflow")
  @Transactional
  public Map<String, Object> process(
      @PathVariable long id, @Valid @RequestBody Workflow input, Authentication auth) {
    var actor = access.actor(auth);
    var current = getFor(id, actor);
    access.require(actor.admin() || actor.developer());
    Long assigned =
        current.get("assigneeId") == null ? null : ((Number) current.get("assigneeId")).longValue();
    if (!actor.admin()) access.require(Objects.equals(assigned, input.assigneeId()));
    if (input.assigneeId() != null
        && db.queryForObject(
                "SELECT COUNT(*) FROM portal_user WHERE id=? AND role='DEVELOPER'",
                Integer.class,
                input.assigneeId())
            != 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "개발담당자를 선택해주세요.");
    if (reviewed(id, ((Number) current.get("completionRound")).intValue(), "ACCEPT"))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "요청자가 결과를 확인한 의뢰입니다.");
    String before = current.get("status").toString();
    Map<String, List<String>> transitions =
        Map.of(
            "접수",
            List.of("검토중", "보류"),
            "검토중",
            List.of("진행중", "보류"),
            "진행중",
            List.of("완료", "보류"),
            "보류",
            List.of("검토중", "진행중"),
            "완료",
            actor.admin() ? List.of("검토중") : List.of());
    if (!before.equals(input.status()) && !transitions.get(before).contains(input.status()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "허용되지 않은 상태 변경입니다.");
    if (List.of("진행중", "완료").contains(input.status()) && input.assigneeId() == null)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "진행 또는 완료 처리에는 담당자 배정이 필요합니다.");
    checkVersion(
        db.update(
            "UPDATE development_request SET"
                + " status=?,assignee_id=?,completion_round=completion_round+CASE WHEN ?='완료' AND"
                + " status<>'완료' THEN 1 ELSE 0 END,version=version+1,updated_at=CURRENT_TIMESTAMP"
                + " WHERE id=? AND version=?",
            input.status(),
            input.assigneeId(),
            input.status(),
            id,
            input.version()));
    String note = input.note().strip();
    if (!Objects.equals(assigned, input.assigneeId())) {
      String name =
          input.assigneeId() == null
              ? "미배정"
              : db.queryForObject(
                  "SELECT display_name FROM portal_user WHERE id=?",
                  String.class,
                  input.assigneeId());
      note = "담당자: " + name + " / " + note;
      if (note.length() > 2000) note = note.substring(0, 2000);
    }
    history(id, actor.id(), "WORKFLOW", before, input.status(), note);
    return get(id, auth);
  }

  private boolean reviewed(long id, int round, String decision) {
    return db.queryForObject(
            "SELECT COUNT(*) FROM request_review WHERE request_id=? AND round=? AND decision=?",
            Integer.class,
            id,
            round,
            decision)
        > 0;
  }

  private List<Map<String, Object>> reviews(long id) {
    return db.query(
        "SELECT round,decision,rating,comment,created_at FROM request_review WHERE request_id=?"
            + " ORDER BY round DESC",
        (rs, n) -> {
          Map<String, Object> m = new LinkedHashMap<>();
          m.put("round", rs.getInt("round"));
          m.put("decision", rs.getString("decision"));
          m.put("rating", rs.getObject("rating"));
          m.put("comment", rs.getString("comment"));
          m.put("createdAt", rs.getObject("created_at", OffsetDateTime.class).toString());
          return m;
        },
        id);
  }

  public record Review(
      @NotNull @Pattern(regexp = "ACCEPT|REWORK") String decision,
      Integer rating,
      @Size(max = 2000) String comment,
      @Min(0) int version) {}

  @PostMapping("/{id}/review")
  @Transactional
  public Map<String, Object> review(
      @PathVariable long id, @Valid @RequestBody Review input, Authentication auth) {
    var actor = access.actor(auth);
    var current = getFor(id, actor);
    access.require(actor.id() == ((Number) current.get("ownerId")).longValue());
    if (!"완료".equals(current.get("status")))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "완료된 의뢰만 평가하거나 보완 요청할 수 있습니다.");
    String comment = input.comment() == null ? "" : input.comment().strip();
    if ("ACCEPT".equals(input.decision())) {
      if (input.rating() == null || input.rating() < 1 || input.rating() > 5)
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "만족도는 1~5점으로 입력해주세요.");
    } else if (input.rating() != null || comment.length() < 10)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "보완할 내용을 10자 이상 입력해주세요.");
    int round = ((Number) current.get("completionRound")).intValue();
    if (reviewed(id, round, "ACCEPT") || reviewed(id, round, "REWORK"))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 확인한 완료 차수입니다.");
    if (round < 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "완료 차수를 확인해주세요.");
    String next = "REWORK".equals(input.decision()) ? "검토중" : "완료";
    checkVersion(
        db.update(
            "UPDATE development_request SET status=?,version=version+1,updated_at=CURRENT_TIMESTAMP"
                + " WHERE id=? AND status='완료' AND version=? AND completion_round=?",
            next,
            id,
            input.version(),
            round));
    db.update(
        "INSERT INTO request_review(request_id,round,owner_id,decision,rating,comment) VALUES"
            + " (?,?,?,?,?,?)",
        id,
        round,
        actor.id(),
        input.decision(),
        input.rating(),
        comment);
    history(
        id,
        actor.id(),
        input.decision(),
        "완료",
        next,
        "REWORK".equals(input.decision())
            ? "보완 요청 (" + round + "차): " + comment
            : "결과 확인 ("
                + round
                + "차): 만족도 "
                + input.rating()
                + "점"
                + (comment.isEmpty() ? "" : " / " + comment));
    return get(id, auth);
  }

  @GetMapping("/{id}/history")
  public List<Map<String, Object>> history(@PathVariable long id, Authentication auth) {
    getFor(id, access.actor(auth));
    return db.query(
        "SELECT h.*,u.display_name FROM request_history h JOIN portal_user u ON h.actor_id=u.id"
            + " WHERE request_id=? ORDER BY h.id DESC",
        (rs, n) -> {
          Map<String, Object> m = new LinkedHashMap<>();
          m.put("id", rs.getLong("id"));
          m.put("actorName", rs.getString("display_name"));
          m.put("action", rs.getString("action"));
          m.put("fromStatus", rs.getString("from_status"));
          m.put("toStatus", rs.getString("to_status"));
          m.put("note", rs.getString("note"));
          m.put("createdAt", rs.getObject("created_at", OffsetDateTime.class).toString());
          return m;
        },
        id);
  }
}
