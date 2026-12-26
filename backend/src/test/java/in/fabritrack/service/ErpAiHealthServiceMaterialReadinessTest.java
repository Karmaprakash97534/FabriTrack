package in.fabritrack.service;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpAiHealthServiceMaterialReadinessTest {
 private ErpBomLineRepository bom;
 private ErpMaterialRepository materials;
 private ErpStockMovementRepository movements;
 private ErpAiHealthService service;
 @BeforeEach void setup() {
  bom=mock(ErpBomLineRepository.class); materials=mock(ErpMaterialRepository.class);
  movements=mock(ErpStockMovementRepository.class);
  RestClient.Builder builder=mock(RestClient.Builder.class);
  when(builder.build()).thenReturn(mock(RestClient.class));
  service=new ErpAiHealthService("", "", builder, materials, bom, movements,
   mock(ErpQualityInspectionRepository.class), mock(ErpProductionOrderRepository.class));
 }
 @Test void aggregatesDuplicateBomRowsAndCalculatesShortage() throws Exception {
  ErpMaterial m=material(7L,"PLY-18","SHEET","2.000");
  when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("WARDROBE"))
   .thenReturn(List.of(line(7L,"1.500","SHEET"),line(7L,"0.500","sheet")));
  when(materials.findById(7L)).thenReturn(Optional.of(m));
  ErpStockMovement receipt=new ErpStockMovement(); receipt.quantityDelta=new BigDecimal("1.000");
  ErpStockMovement issue=new ErpStockMovement(); issue.quantityDelta=new BigDecimal("-0.500");
  when(movements.findByMaterialIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(receipt,issue));
  Map<?,?> result=readiness("WARDROBE","2.000");
  assertEquals("SHORTAGE",result.get("status"));
  Map<?,?> row=(Map<?,?>)((List<?>)result.get("materials")).get(0);
  assertEquals(new BigDecimal("4.000"),row.get("required"));
  assertEquals(new BigDecimal("2.500"),row.get("available"));
  assertEquals(new BigDecimal("1.500"),row.get("shortage"));
 }
 @Test void flagsUnitMismatchForDataReview() throws Exception {
  when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE")).thenReturn(List.of(line(8L,"1.000","METRE")));
  when(materials.findById(8L)).thenReturn(Optional.of(material(8L,"STEEL-01","KG","10.000")));
  Map<?,?> result=readiness("TABLE","1.000");
  assertEquals("DATA_REVIEW",result.get("status"));
  assertEquals("UNIT_MISMATCH",((Map<?,?>)((List<?>)result.get("materials")).get(0)).get("status"));
  verify(movements,never()).findByMaterialIdOrderByCreatedAtDesc(8L);
 }
 @Test void flagsUnavailableMaterialForDataReview() throws Exception {
  when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("CHAIR")).thenReturn(List.of(line(9L,"1.000","PCS")));
  when(materials.findById(9L)).thenReturn(Optional.empty());
  Map<?,?> result=readiness("CHAIR","5.000");
  assertEquals("DATA_REVIEW",result.get("status"));
  assertEquals("MATERIAL_UNAVAILABLE",((Map<?,?>)((List<?>)result.get("materials")).get(0)).get("status"));
 }
 @Test void marksMissingBomAndMissingProductCodeForReview() throws Exception {
  when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("NO-BOM")).thenReturn(List.of());
  Map<?,?> missingBom=readiness("NO-BOM","1.000");
  assertEquals("BOM_MISSING",missingBom.get("status"));
  Map<String,Object> noCode=Map.of("order_number","MO-NOCODE","product_name","No code",
   "product_code","","production_quantity",BigDecimal.ONE);
  Method method=ErpAiHealthService.class.getDeclaredMethod("buildMaterialReadiness",List.class);
  method.setAccessible(true);
  Map<?,?> missingCode=(Map<?,?>)((List<?>)method.invoke(service,List.of(noCode))).get(0);
  assertEquals("PRODUCT_CODE_MISSING",missingCode.get("status"));
 }
 @Test void clampsNegativeCalculatedStockToZero() throws Exception {
  when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("BENCH")).thenReturn(List.of(line(10L,"1.000","PCS")));
  when(materials.findById(10L)).thenReturn(Optional.of(material(10L,"SCREW","PCS","1.000")));
  ErpStockMovement issue=new ErpStockMovement(); issue.quantityDelta=new BigDecimal("-3.000");
  when(movements.findByMaterialIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(issue));
  Map<?,?> result=readiness("BENCH","1.000");
  Map<?,?> row=(Map<?,?>)((List<?>)result.get("materials")).get(0);
  assertEquals("SHORTAGE",result.get("status"));
  assertEquals(new BigDecimal("0.000"),row.get("available"));
  assertEquals(new BigDecimal("1.000"),row.get("shortage"));
 }
 private Map<?,?> readiness(String code,String qty) throws Exception {
  Method method=ErpAiHealthService.class.getDeclaredMethod("buildMaterialReadiness",List.class);
  method.setAccessible(true);
  Map<String,Object> input=Map.of("order_number","MO-TEST","product_name","Test product",
   "product_code",code,"production_quantity",new BigDecimal(qty));
  return (Map<?,?>)((List<?>)method.invoke(service,List.of(input))).get(0);
 }
 private static ErpBomLine line(Long id,String qty,String unit) {
  ErpBomLine line=new ErpBomLine(); line.materialId=id;
  line.quantityPerUnit=new BigDecimal(qty); line.unit=unit; return line;
 }
 private static ErpMaterial material(Long id,String sku,String unit,String stock) {
  ErpMaterial m=new ErpMaterial(); m.id=id; m.sku=sku; m.name=sku+" material";
  m.unit=unit; m.openingStock=new BigDecimal(stock); m.active=true; return m;
 }
}
