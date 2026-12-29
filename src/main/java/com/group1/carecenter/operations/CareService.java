package com.group1.carecenter.operations;

import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class CareService {
    public record Resident(long id, String name, int careLevel, String status) {}
    public record Bed(long id, String label, boolean occupied) {}
    public record Stay(long id, long residentId, long bedId, String admittedAt, String dischargedAt) {}
    public record CareRecord(long id, long residentId, String note, String author, String createdAt) {}
    public record Summary(int residents, int active, int beds, int records) {}
    private final JdbcTemplate db;
    public CareService(JdbcTemplate db) { this.db = db; }

    private long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    public List<Resident> residents(int offset, int limit) {
        return db.query("SELECT id,name,care_level,status FROM cc_resident ORDER BY id DESC LIMIT ? OFFSET ?",
            (r,n) -> new Resident(r.getLong(1), r.getString(2), r.getInt(3), r.getString(4)), limit, offset);
    }
    public List<Bed> beds() {
        return db.query("SELECT b.id,b.label,CASE WHEN s.id IS NULL THEN 0 ELSE 1 END FROM cc_bed b LEFT JOIN cc_stay s ON s.active_bed_id=b.id ORDER BY b.id",
            (r,n) -> new Bed(r.getLong(1), r.getString(2), r.getBoolean(3)));
    }
    private String stamp(Timestamp t) { return t == null ? null : t.toInstant().toString(); }
    public List<Stay> stays() {
        return db.query("SELECT id,resident_id,bed_id,admitted_at,discharged_at FROM cc_stay ORDER BY id DESC LIMIT 200",
            (r,n) -> new Stay(r.getLong(1),r.getLong(2),r.getLong(3),stamp(r.getTimestamp(4)),stamp(r.getTimestamp(5))));
    }
    public List<CareRecord> records() {
        return db.query("SELECT id,resident_id,note,author,created_at FROM cc_care_record ORDER BY id DESC LIMIT 200",
            (r,n) -> new CareRecord(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),stamp(r.getTimestamp(5))));
    }
    public Summary summary() {
        return new Summary(count("SELECT COUNT(*) FROM cc_resident"), count("SELECT COUNT(*) FROM cc_stay WHERE active_resident_id IS NOT NULL"),
            count("SELECT COUNT(*) FROM cc_bed"), count("SELECT COUNT(*) FROM cc_care_record"));
    }
    private int count(String sql) { return db.queryForObject(sql, Integer.class); }
    private void audit(String actor, String action, long id) {
        db.update("INSERT INTO cc_audit(actor,action,target_id) VALUES (?,?,?)", actor, action, id);
    }
    @Transactional
    public long createResident(String name, int level, String actor) {
        long id = insert("INSERT INTO cc_resident(name,care_level,status) VALUES (?,?,'WAITING')", name.trim(), level);
        audit(actor,"CREATE_RESIDENT",id);
        return id;
    }
    @Transactional
    public long createBed(String label, String actor) {
        long id = insert("INSERT INTO cc_bed(label) VALUES (?)", label.trim());
        audit(actor,"CREATE_BED",id);
        return id;
    }
    @Transactional
    public void updateResident(long id, String name, int level, String actor) {
        lockResident(id);
        db.update("UPDATE cc_resident SET name=?,care_level=? WHERE id=?", name.trim(), level, id);
        audit(actor,"UPDATE_RESIDENT",id);
    }
    @Transactional
    public void updateBed(long id, String label, String actor) {
        lockBed(id);
        db.update("UPDATE cc_bed SET label=? WHERE id=?", label.trim(), id);
        audit(actor,"UPDATE_BED",id);
    }
    private String lockResident(long id) {
        List<String> rows = db.query("SELECT status FROM cc_resident WHERE id=? FOR UPDATE", (r,n) -> r.getString(1), id);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Resident not found");
        return rows.get(0);
    }
    private void lockBed(long id) {
        List<Long> rows = db.query("SELECT id FROM cc_bed WHERE id=? FOR UPDATE", (r,n) -> r.getLong(1), id);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Bed not found");
    }
    @Transactional
    public long admit(long resident, long bed, String actor) {
        String status = lockResident(resident);
        lockBed(bed);
        if (status.equals("ACTIVE")) throw new ResponseStatusException(CONFLICT, "Resident already admitted");
        Integer occupied = db.queryForObject("SELECT COUNT(*) FROM cc_stay WHERE active_bed_id=?", Integer.class, bed);
        if (occupied != 0) throw new ResponseStatusException(CONFLICT, "Bed is occupied");
        long id = insert("INSERT INTO cc_stay(resident_id,bed_id,active_resident_id,active_bed_id) VALUES (?,?,?,?)",
            resident,bed,resident,bed);
        db.update("UPDATE cc_resident SET status='ACTIVE' WHERE id=?", resident);
        audit(actor,"ADMIT",id);
        return id;
    }
    @Transactional
    public void discharge(long stayId, String actor) {
        List<long[]> rows = db.query("SELECT resident_id,bed_id FROM cc_stay WHERE id=?", (r,n) -> new long[]{r.getLong(1),r.getLong(2)}, stayId);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Stay not found");
        long resident = rows.get(0)[0], bed = rows.get(0)[1];
        lockResident(resident);
        lockBed(bed);
        int changed = db.update("UPDATE cc_stay SET discharged_at=CURRENT_TIMESTAMP,active_resident_id=NULL,active_bed_id=NULL WHERE id=? AND active_resident_id IS NOT NULL", stayId);
        if (changed == 0) throw new ResponseStatusException(CONFLICT, "Stay already discharged");
        db.update("UPDATE cc_resident SET status='DISCHARGED' WHERE id=?",resident);
        audit(actor,"DISCHARGE",stayId);
    }
    @Transactional
    public long addRecord(long resident, String note, String actor) {
        if (!lockResident(resident).equals("ACTIVE")) throw new ResponseStatusException(CONFLICT, "Resident is not admitted");
        long id = insert("INSERT INTO cc_care_record(resident_id,note,author) VALUES (?,?,?)",resident,note.trim(),actor);
        audit(actor,"ADD_CARE_RECORD",id);
        return id;
    }
}
