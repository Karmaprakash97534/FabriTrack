package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
 private final EnquiryRepository enquiries;
 private final WorkerRepository workers;
 private final ProjectRepository projects;
 private final QuotationRepository quotations;
 private final CustomerRepository customers;
 private final ProjectUpdateRepository projectUpdates;
 private final PaymentRepository payments;
 public ApiController(EnquiryRepository e, WorkerRepository w, ProjectRepository p, QuotationRepository q, CustomerRepository c, ProjectUpdateRepository pu, PaymentRepository pay) {
  this.enquiries=e; this.workers=w; this.projects=p; this.quotations=q; this.customers=c; this.projectUpdates=pu; this.payments=pay;
 }
 @GetMapping("/dashboard")
 public Map<String,Object> dashboard() {
  Map<String,Object> m=new LinkedHashMap<>();
  m.put("enquiries",enquiries.count()); m.put("workers",workers.count()); m.put("projects",projects.count());
  m.put("quotations",quotations.count());
  m.put("activeProjects",projects.findAll().stream().filter(p->!"COMPLETED".equalsIgnoreCase(p.status)).count());
  return m;
 }
 @GetMapping("/customers")
 public List<Map<String,Object>> allCustomers() {
  return customers.findAll().stream().map(c -> {
   Map<String,Object> row=new LinkedHashMap<>(); row.put("id",c.id); row.put("fullName",c.fullName);
   row.put("email",c.email); row.put("phone",c.phone); return row;
  }).toList();
 }
 @GetMapping("/enquiries") public List<Enquiry> allEnquiries(){return enquiries.findAll();}
 @PostMapping("/enquiries") @ResponseStatus(HttpStatus.CREATED)
 public Enquiry addEnquiry(@RequestBody Enquiry e) {
  if(blank(e.customerName)||blank(e.phone)||blank(e.workType)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer name, phone and work type are required");
  if(overLimit(e.customerName,120)||overLimit(e.phone,25)||overLimit(e.workType,100)
      ||overLimit(e.material,80)||overLimit(e.dimensions,120)||overLimit(e.location,180)||overLimit(e.notes,2000)
      ||overLimit(e.marketingSource,40)||overLimit(e.marketingCampaign,120))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"One or more enquiry fields exceed the allowed length");
  if(e.quantity!=null && (e.quantity<1 || e.quantity>10000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantity must be between 1 and 10000");
  // Public submissions must never update an existing record or set trusted fields.
  e.id=null;
  e.customerId=null;
  e.status="NEW";
  e.marketingSource=normalizeMarketingSource(e.marketingSource);
  e.marketingCampaign=blank(e.marketingCampaign)?null:e.marketingCampaign.trim();
  e.createdAt=java.time.LocalDateTime.now();
  if(e.quantity==null) e.quantity=1;
  return enquiries.save(e);
 }
 @GetMapping("/workers") public List<Worker> allWorkers(){return workers.findAll();}
 @PostMapping("/workers") @ResponseStatus(HttpStatus.CREATED)
 public Worker addWorker(@RequestBody Worker w) {
  if(blank(w.fullName)||blank(w.phone)||blank(w.trade)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Name, phone and trade are required");
  if(w.availability==null) w.availability="AVAILABLE";
  return workers.save(w);
 }
 @GetMapping("/workers/suggest")
 public List<String> suggestWorkerSkills(@RequestParam String prefix) {
  String normalized=prefix==null?"":prefix.trim().toLowerCase(Locale.ROOT);
  if(normalized.length()<2) return List.of();
  if(normalized.length()>40)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Skill prefix must be 40 characters or fewer");
  SkillTrie trie=new SkillTrie();
  workers.findAll().forEach(worker -> {
   String searchable=String.valueOf(worker.trade)+" "+String.valueOf(worker.skillNotes);
   Arrays.stream(searchable.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
    .filter(token->token.length()>1).forEach(trie::insert);
  });
  return trie.suggest(normalized,8);
 }

 private static final class SkillTrie {
  private static final class Node {
   final Map<Character,Node> children=new TreeMap<>();
   boolean terminal;
  }
  private final Node root=new Node();
  void insert(String word) {
   Node node=root;
   for(char ch:word.toCharArray()) node=node.children.computeIfAbsent(ch,k->new Node());
   node.terminal=true;
  }
  List<String> suggest(String prefix,int limit) {
   Node node=root;
   for(char ch:prefix.toCharArray()) {
    node=node.children.get(ch);
    if(node==null) return List.of();
   }
   List<String> results=new ArrayList<>();
   collect(node,new StringBuilder(prefix),results,limit);
   return results;
  }
  private void collect(Node node,StringBuilder word,List<String> results,int limit) {
   if(results.size()>=limit) return;
   if(node.terminal) results.add(word.toString());
   for(Map.Entry<Character,Node> entry:node.children.entrySet()) {
    if(results.size()>=limit) break;
    word.append(entry.getKey());
    collect(entry.getValue(),word,results,limit);
    word.deleteCharAt(word.length()-1);
   }
  }
 }

 @GetMapping("/workers/match")
 public List<Map<String,Object>> matchWorkers(@RequestParam String workType) {
  if(blank(workType) || workType.trim().length()>100)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a work type between 1 and 100 characters");
  Set<String> terms=Arrays.stream(workType.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
   .filter(term->term.length()>1).collect(java.util.stream.Collectors.toSet());
  return workers.findAll().stream().map(worker -> {
   String searchable=(String.valueOf(worker.trade)+" "+String.valueOf(worker.skillNotes)).toLowerCase(Locale.ROOT);
   Set<String> skills=Arrays.stream(searchable.split("[^a-z0-9]+"))
    .filter(term->term.length()>1).collect(java.util.stream.Collectors.toSet());
   long matched=terms.stream().filter(skills::contains).count();
   int score=terms.isEmpty()?0:(int)Math.round(100.0*matched/terms.size());
   if(matched>0 && "AVAILABLE".equalsIgnoreCase(worker.availability)) score=Math.min(100,score+10);
   Map<String,Object> result=new LinkedHashMap<>();
   result.put("id",worker.id); result.put("fullName",worker.fullName); result.put("trade",worker.trade);
   result.put("availability",worker.availability); result.put("experienceYears",worker.experienceYears);
   result.put("skillNotes",worker.skillNotes); result.put("matchScore",score);
   return result;
  }).filter(row->((Number)row.get("matchScore")).intValue()>0)
   .sorted(Comparator.<Map<String,Object>>comparingInt(row->((Number)row.get("matchScore")).intValue()).reversed()
    .thenComparing(row->"AVAILABLE".equalsIgnoreCase(String.valueOf(row.get("availability")))?0:1)
    .thenComparing(Comparator.comparingInt((Map<String,Object> row)->row.get("experienceYears") instanceof Number n?n.intValue():0).reversed()))
   .toList();
 }
 @GetMapping("/projects/priority-queue")
 public List<Map<String,Object>> projectPriorityQueue() {
  // A min-heap keeps the nearest target date at the head of the queue.
  // Completed projects are not actionable and are intentionally excluded.
  PriorityQueue<Project> queue = new PriorityQueue<>(
   Comparator.comparing((Project p) -> p.targetDate, Comparator.nullsLast(Comparator.naturalOrder()))
    .thenComparing(p -> p.id, Comparator.nullsLast(Comparator.naturalOrder())));
  projects.findAll().stream()
   .filter(p -> !"COMPLETED".equalsIgnoreCase(p.status))
   .forEach(queue::offer);

  java.time.LocalDate today=java.time.LocalDate.now();
  List<Map<String,Object>> result=new ArrayList<>();
  while(!queue.isEmpty()) {
   Project project=queue.poll();
   Long daysRemaining=project.targetDate==null?null:
    java.time.temporal.ChronoUnit.DAYS.between(today,project.targetDate);
   String priority=daysRemaining==null?"UNSCHEDULED":
    daysRemaining<0?"OVERDUE":daysRemaining<=7?"DUE_SOON":"UPCOMING";
   Map<String,Object> row=new LinkedHashMap<>();
   row.put("projectId",project.id); row.put("projectName",project.projectName);
   row.put("customerName",project.customerName); row.put("workType",project.workType);
   row.put("status",project.status); row.put("targetDate",project.targetDate);
   row.put("daysRemaining",daysRemaining); row.put("priority",priority);
   result.add(row);
  }
  return result;
 }
 @GetMapping("/projects") public List<Project> allProjects(){return projects.findAll();}
 @PostMapping("/projects") @ResponseStatus(HttpStatus.CREATED)
 public Project addProject(@RequestBody Project p) {
  if(blank(p.projectName)||blank(p.customerName)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Project and customer names are required");
  if(p.status==null) p.status="PLANNING";
  if(p.assignedWorkerId!=null && !workers.existsById(p.assignedWorkerId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Worker ID not found");
  if(p.customerId!=null) {
   Customer c=customers.findById(p.customerId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer ID not found"));
   p.customerName=c.fullName;
  }
  return projects.save(p);
 }
 @GetMapping("/quotations") public List<Quotation> allQuotations(){return quotations.findAll();}
 @PostMapping("/quotations") @ResponseStatus(HttpStatus.CREATED)
 public Quotation addQuotation(@RequestBody Quotation q) {
  validateQuotation(q);
  Customer customer=customers.findById(q.customerId)
   .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer ID not found"));
  q.id=null;
  q.customerName=customer.fullName;
  q.unitRate=q.unitRate.setScale(2,java.math.RoundingMode.HALF_UP);
  q.totalAmount=q.unitRate.multiply(BigDecimal.valueOf(q.quantity)).setScale(2,java.math.RoundingMode.HALF_UP);
  q.status=normalizeAdminQuotationStatus(q.status==null?"DRAFT":q.status);
  q.createdAt=java.time.LocalDateTime.now();
  return quotations.save(q);
 }

 @PutMapping("/enquiries/{id}")
 public Enquiry updateEnquiry(@PathVariable Long id,@RequestBody Enquiry input) {
  Enquiry e=enquiries.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found"));
  if(blank(input.customerName)||blank(input.phone)||blank(input.workType)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer name, phone and work type are required");
  if(overLimit(input.customerName,120)||overLimit(input.phone,25)||overLimit(input.workType,100)
      ||overLimit(input.material,80)||overLimit(input.dimensions,120)||overLimit(input.location,180)||overLimit(input.notes,2000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"One or more enquiry fields exceed the allowed length");
  if(input.quantity!=null && (input.quantity<1 || input.quantity>10000))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantity must be between 1 and 10000");
  e.customerName=input.customerName; e.phone=input.phone; e.workType=input.workType; e.material=input.material;
  e.dimensions=input.dimensions; e.quantity=input.quantity==null?1:input.quantity;
  e.location=input.location; e.installationRequired=input.installationRequired; e.notes=input.notes;
  if(input.status!=null) e.status=normalizeEnquiryStatus(input.status);
  return enquiries.save(e);
 }
 @DeleteMapping("/enquiries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void deleteEnquiry(@PathVariable Long id) {
  if(!enquiries.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
  enquiries.deleteById(id);
 }
 @PutMapping("/workers/{id}")
 public Worker updateWorker(@PathVariable Long id,@RequestBody Worker input) {
  Worker w=workers.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Worker not found"));
  if(blank(input.fullName)||blank(input.phone)||blank(input.trade)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Name, phone and trade are required");
  w.fullName=input.fullName; w.phone=input.phone; w.trade=input.trade; w.experienceYears=input.experienceYears;
  w.workMode=input.workMode; w.availability=input.availability; w.skillNotes=input.skillNotes;
  return workers.save(w);
 }
 @DeleteMapping("/workers/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void deleteWorker(@PathVariable Long id) {
  if(!workers.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Worker not found");
  if(projects.findAll().stream().anyMatch(p->Objects.equals(p.assignedWorkerId,id)))
   throw new ResponseStatusException(HttpStatus.CONFLICT,"Worker is assigned to a project. Reassign the project before deleting this worker.");
  workers.deleteById(id);
 }
 @PutMapping("/projects/{id}")
 public Project updateProject(@PathVariable Long id,@RequestBody Project input) {
  Project p=projects.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));
  if(blank(input.projectName)||blank(input.customerName)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Project and customer names are required");
  if(input.assignedWorkerId!=null && !workers.existsById(input.assignedWorkerId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Worker ID not found");
  if(input.customerId!=null) {
   Customer c=customers.findById(input.customerId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer ID not found"));
   p.customerId=c.id; p.customerName=c.fullName;
  } else { p.customerId=null; p.customerName=input.customerName; }
  p.projectName=input.projectName; p.workType=input.workType; p.location=input.location;
  p.targetDate=input.targetDate; p.assignedWorkerId=input.assignedWorkerId; p.notes=input.notes;
  if(input.status!=null) p.status=input.status;
  return projects.save(p);
 }
 @DeleteMapping("/projects/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void deleteProject(@PathVariable Long id) {
  if(!projects.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found");
  projects.deleteById(id);
 }
 @PutMapping("/quotations/{id}")
 @Transactional
 public Quotation updateQuotation(@PathVariable Long id,@RequestBody Quotation input) {
  Quotation q=quotations.findByIdForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Quotation not found"));
  if("APPROVED".equalsIgnoreCase(q.status)||"REJECTED".equalsIgnoreCase(q.status))
   throw new ResponseStatusException(HttpStatus.CONFLICT,"A customer-decided quotation is locked and cannot be edited");
  validateQuotation(input);
  Customer customer=customers.findById(input.customerId)
   .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer ID not found"));
  BigDecimal revisedRate=input.unitRate.setScale(2,java.math.RoundingMode.HALF_UP);
  BigDecimal revisedTotal=revisedRate.multiply(BigDecimal.valueOf(input.quantity)).setScale(2,java.math.RoundingMode.HALF_UP);
  BigDecimal alreadyPaid=payments.findByQuotationId(id).stream().map(x->x.amount).reduce(BigDecimal.ZERO,BigDecimal::add);
  if(revisedTotal.compareTo(alreadyPaid)<0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"Quotation total cannot be reduced below payments already recorded");
  q.customerId=customer.id; q.customerName=customer.fullName;
  q.workDescription=input.workDescription.trim(); q.material=blank(input.material)?null:input.material.trim();
  q.quantity=input.quantity; q.unitRate=revisedRate; q.totalAmount=revisedTotal;
  if(input.status!=null) q.status=normalizeAdminQuotationStatus(input.status);
  return quotations.save(q);
 }

 private void validateQuotation(Quotation q) {
  if(q.customerId==null||blank(q.customerName)||blank(q.workDescription)||q.quantity==null||q.unitRate==null)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select a registered customer account, and provide customer, description, quantity and rate");
  if(q.quantity<1||q.quantity>10000||q.unitRate.compareTo(BigDecimal.ZERO)<0
      ||q.unitRate.precision()>12||q.unitRate.scale()>2)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quantity must be 1–10000 and unit rate must be non-negative with at most two decimal places");
  if(overLimit(q.customerName,120)||overLimit(q.workDescription,500)||overLimit(q.material,80))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Quotation text exceeds the allowed length");
 }

 private String normalizeMarketingSource(String source) {
  if(blank(source)) return "DIRECT";
  String normalized=source.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]","");
  return Set.of("DIRECT","GOOGLE","SOCIAL","WHATSAPP","REFERRAL","EMAIL","OTHER").contains(normalized)?normalized:"OTHER";
 }
 private String normalizeEnquiryStatus(String status) {
  String normalized=status.trim().toUpperCase(Locale.ROOT);
  if(!Set.of("NEW","CONTACTED","QUOTED","CONVERTED","CLOSED","COMPLETED").contains(normalized))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid enquiry status");
  return normalized;
 }
 private String normalizeAdminQuotationStatus(String status) {
  String normalized=status.trim().toUpperCase(Locale.ROOT);
  if(!Set.of("DRAFT","SENT").contains(normalized))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Admin can set only DRAFT or SENT; customer approval or rejection must come from the customer portal");
  return normalized;
 }
 @DeleteMapping("/quotations/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void deleteQuotation(@PathVariable Long id) {
  if(!quotations.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Quotation not found");
  if(!payments.findByQuotationId(id).isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Quotation has payment history and cannot be deleted");
  quotations.deleteById(id);
 }

 @PostMapping("/projects/{id}/updates")
 @ResponseStatus(HttpStatus.CREATED)
 public ProjectUpdate addProjectUpdate(@PathVariable Long id, @RequestBody Map<String,String> body) {
  Project project=projects.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));
  String message=body.getOrDefault("message","").trim();
  String status=body.getOrDefault("status","").trim();
  String delivery=body.getOrDefault("deliveryStatus","").trim();
  String photoUrl=body.getOrDefault("photoUrl","").trim();
  if(message.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Update message is required");
  if(message.length()>1200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Update message is too long");
  if(!photoUrl.isBlank() && !(photoUrl.startsWith("https://") || photoUrl.startsWith("http://")))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Photo link must start with http:// or https://");
  if(!status.isBlank()) project.status=status;
  if(!delivery.isBlank()) project.deliveryStatus=delivery;
  projects.save(project);
  ProjectUpdate update=new ProjectUpdate(); update.projectId=id; update.message=message;
  update.status=status.isBlank()?project.status:status; update.photoUrl=photoUrl.isBlank()?null:photoUrl;
  return projectUpdates.save(update);
 }


 @GetMapping("/payments")
 public List<Map<String,Object>> allPayments() {
  return payments.findAll().stream().sorted(Comparator.comparing((Payment x)->x.paidAt).reversed()).map(x -> {
   Map<String,Object> row=new LinkedHashMap<>(); row.put("id",x.id); row.put("quotationId",x.quotationId);
   row.put("customerName",x.customerName); row.put("amount",x.amount); row.put("method",x.method);
   row.put("reference",x.reference); row.put("paidAt",x.paidAt); return row;
  }).toList();
 }
 @PostMapping("/payments") @ResponseStatus(HttpStatus.CREATED)
 @Transactional
 public Payment recordPayment(@RequestBody Payment input) {
  if(input.quotationId==null || input.amount==null || input.amount.compareTo(BigDecimal.ZERO)<=0)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select a quotation and enter a payment amount greater than zero");
  if(input.amount.scale()>2 || input.amount.precision()>12)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Payment amount must have at most two decimal places");
  if(blank(input.method) || !Set.of("CASH","BANK_TRANSFER","UPI","CHEQUE","CARD","OTHER").contains(input.method.trim().toUpperCase(Locale.ROOT)))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid payment method");
  if(overLimit(input.reference,100)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Payment reference is too long");
  Quotation quotation=quotations.findByIdForUpdate(input.quotationId)
   .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Quotation not found"));
  BigDecimal paid=payments.findByQuotationId(quotation.id).stream().map(x->x.amount)
   .reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal total=quotation.totalAmount==null?BigDecimal.ZERO:quotation.totalAmount;
  if(input.amount.compareTo(total.subtract(paid))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"Payment exceeds the outstanding quotation balance");
  Payment saved=new Payment(); saved.quotationId=quotation.id; saved.customerName=quotation.customerName;
  saved.amount=input.amount.setScale(2,java.math.RoundingMode.HALF_UP);
  saved.method=input.method.trim().toUpperCase(Locale.ROOT);
  saved.reference=blank(input.reference)?null:input.reference.trim();
  saved.paidAt=java.time.LocalDateTime.now();
  return payments.save(saved);
 }

 private boolean blank(String s){return s==null||s.trim().isEmpty();}
 private boolean overLimit(String s,int max){return s!=null&&s.length()>max;}
}
