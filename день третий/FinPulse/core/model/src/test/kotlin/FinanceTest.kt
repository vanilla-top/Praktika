package fin.pulse

import org.junit.Test
import org.junit.Assert.*

class FinanceTest {
 @Test fun precision(){
  assertEquals(12345L,"123,45".cents())
  assertEquals(1L,"0.01".cents())
  assertNull("1.234".cents())
  assertNull("99999999999999999999".cents())
 }
 @Test fun thresholds(){
  val b=Budget("food",10001,"2026-01",Currency.RUB)
  assertEquals(0,b.threshold(8000))
  assertEquals(80,b.threshold(8001))
  assertEquals(80,b.threshold(10000))
  assertEquals(100,b.threshold(10001))
 }
 @Test fun transfer(){
  val t=Transaction("1","card","move",510,Kind.TRANSFER,0,destination="cash")
  assertEquals(-510L,t.effect("card"))
  assertEquals(510L,t.effect("cash"))
  assertEquals(0L,t.effect("deposit"))
 }
 @Test fun correction(){
  val t=Transaction("2","cash","food",500,Kind.EXPENSE,1)
  val changed=t.copy(amount=600,type=Kind.INCOME)
  assertEquals(1100L,changed.effect("cash")-t.effect("cash"))
 }
}
