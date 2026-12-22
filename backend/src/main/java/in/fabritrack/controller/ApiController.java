package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins="*")
public class ApiController {
 private final EnquiryRepository enquiries;
 private final WorkerRepository workers;
 private final ProjectRepository projects;
 private final QuotationRepository quotations;
 public ApiController(EnquiryRepository e, WorkerRepository w, ProjectRepository p, QuotationRepository q) {
  this.enquiries=e; this.workers=w; this.projects=p; this.quotations=q;
 }
 @GetMapping("/dashboard")
 public Map<String,Object> dashboard() {
  Map<String,Object> m=new LinkedHashMap<>();
  m.put("enquiries",enquiries.count()); m.put("workers",workers.count()); m.put("projects",projects.count());
  m.put("quotations",quotations.count());
  m.put("activeProjects",projects.findAll().stream().filter(p->!"COMPLETED".equalsIgnoreCase(p.status)).count());
  return m;
 }
 @GetMapping("/enquiries") public List<Enquiry> allEnquiries(){return enquiries.findAll();}
 @PostMapping("/enquiries") @ResponseStatus(HttpStatus.CREATED)
 public Enquiry addEnquiry(@RequestBody Enquiry e) {
  if(blank(e.customerName)||blank(e.phone)||blank(e.workType)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer name, phone and work type are required");
  if(e.quantity==null||e.quantity<1) e.quantity=1;
  if(e.status==null) e.status="NEW";
  return enquiries.save(e);
 }
 @GetMapping("/workers") public List<Worker> allWorkers(){return workers.findAll();}
 @PostMapping("/workers") @ResponseStatus(HttpStatus.CREATED)
 public Worker addWorker(@RequestBody Worker w) {
  if(blank(w.fullName)||blank(w.phone)||blank(w.trade)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Name, phone and trade are required");
  if(w.availability==null) w.availability="AVAILABLE";
  return workers.save(w);
 }
 @GetMapping("/projects") public List<Project> allProjects(){return projects.findAll();}
 @PostMapping("/projects") @ResponseStatus(HttpStatus.CREATED)
 public Project addProject(@RequestBody Project p) {
  if(blank(p.projectName)||blank(p.customerName)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Project and customer names are required");
  if(p.status==null) p.status="PLANNING";
  if(p.assignedWorkerId!=null && !workers.existsById(p.assignedWorkerId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Worker ID not found");
  return projects.save(p);
 }
 @GetMapping("/quotations") public List<Quotation> allQuotations(){return quotations.findAll();}
 @PostMapping("/quotations") @ResponseStatus(HttpStatus.CREATED)
 public Quotation addQuotation(@RequestBody Quotation q) {
  if(blank(q.customerName)||blank(q.workDescription)||q.quantity==null||q.unitRate==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer, description, quantity and rate are required");
  if(q.quantity<1||q.unitRate.compareTo(BigDecimal.ZERO)<0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantity must be positive and rate cannot be negative");
  q.totalAmount=q.unitRate.multiply(BigDecimal.valueOf(q.quantity));
  if(q.status==null) q.status="DRAFT";
  return quotations.save(q);
 }
 private boolean blank(String s){return s==null||s.trim().isEmpty();}
}
