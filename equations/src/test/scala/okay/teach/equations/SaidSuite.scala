package okay.teach.equations

import okay.calc.{Quantity, Units}

class SaidSuite extends munit.FunSuite:
  private def said(text: String) = Said.in(text).map(_.words)
  private def is(text: String, si: String*)(using munit.Location) =
    assertEquals(Said.in(text).map(_.quantity), si.toVector.map(s => Quantity.parse(s).get), Said.in(text).toString)

  test("numbers with their units, in four languages, as people write them"):
    is("How much energy has a 30 kg box at 0.5 m/s?", "30 kg", "0.5 m/s")
    is("a car going 80 kilometres per hour for 2 hours", "80 km/h", "2 h")
    is("Машина массой 1,5 тонны едет 90 км/ч", "1.5 t", "90 km/h")
    is("тело 2 кг движется со скоростью 3 метра в секунду", "2 kg", "3 m/s")
    is("Rower jedzie 15 metrów na sekundę przez 10 minut", "15 m/s", "10 min")
    is("Сила 200 ньютонов на площадь 4 квадратных метра", "200 N", "4 m^2")
    is("сила 50 Н тисне на 0,2 м²", "50 N", "0.2 m^2")
    is("pressing 500N on 20 cm2", "500 N", "20 cm^2")
    is("a 1,200-kg car, 20 m/s.", "1200 kg", "20 m/s")

  test("a power is no number; a comma before a unit in Cyrillic is of a fraction"):
    assertEquals(Said.in("710 kg/m^3").map(_.words), Vector("710 kg/m^3"))
    assertEquals(Said.in("2 м^3").map(_.words), Vector("2 м^3"))
    assertEquals(Said.in("about 10^(-21) m").map(_.words), Vector("10"))
    assertEquals(Said.in("1,429 кг/м³").map(_.quantity.value), okay.calc.Rational.parse("1.429").toVector)
    assertEquals(Said.in("1,429 kg").map(_.quantity.value), okay.calc.Rational.parse("1429").toVector)

  test("the words are the text's own; a unit does not go past a comma; no unit is a plain number"):
    assertEquals(said("30 kg, 5 m/s"), Vector("30 kg", "5 m/s"))
    assertEquals(said("3 metres tall"), Vector("3 metres"))
    is("5 boxes of 2 kg", "5", "2 kg")
    is("1 200 000 J", "1200000 J")
    assertEquals(Units.parse("m/s").map(_.dim), Said.in("10 m/s").headOption.map(_.quantity.dim))
