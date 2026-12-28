package okay.teach.page

import okay.calc.Expr
import okay.teach.Place

class WrittenSuite extends munit.FunSuite:
  private def said(e: String, names: (String, String)*) =
    Written.expr(Expr.parse(e).toOption.get, names.toMap.withDefault(identity))

  test("a law in words, and with its values: brackets only where they are needed"):
    assertEquals(said("0.5 * m * v^2", "m" -> "mass", "v" -> "final speed"), "½ · mass · (final speed)²")
    assertEquals(said("0.5 * m * v^2", "m" -> "2 kg", "v" -> "50 km/h"), "½ · 2 kg · (50 km/h)²")
    assertEquals(said("d / v", "d" -> "300 km", "v" -> "80 km/h"), "300 km / (80 km/h)")
    assertEquals(said("(v - u) / t"), "(v − u) / t")
    assertEquals(said("u * t + 1 / 2 * a * t^2"), "u · t + ½ · a · t²")
    assertEquals(said("a - (b - c)"), "a − (b − c)")
    assertEquals(said("a / (b * c)"), "a / (b · c)")
    assertEquals(said("sqrt(e / (0.5 * m))"), "√(2 · e / m)")
    assertEquals(said("e / v^2 / (1 / 2)"), "2 · e / v²")
    assertEquals(said("e / h / g"), "e / (h · g)")
    assertEquals(said("(u + v) * t / 2"), "(u + v) · t / 2")
    assertEquals(said("d / t", "d" -> "3 km/h"), "(3 km/h) / t")

  test("a page's line in usual notation, or not at all"):
    assertEquals(Written.line("E_k = (1)/(2) m v^(2)"), Some("Eₖ = ½ m v²"))
    assertEquals(Written.line("v = (Δ s)/(Δ t)"), Some("v = Δs/Δt"))
    assertEquals(Written.line("𝒗 = 𝒖 + 𝒂 t"), Some("v = u + a t"))
    assertEquals(Written.line("K = (m)/(2) 𝐗 ⋅ 𝐗 = (1)/(2) m 𝐯^(2)"), Some("K = ½ m v²"))
    assertEquals(Written.line("u^(α) = (d x^(α))/(d τ)"), None)
    assertEquals(Written.line("kinetic [Ek = ½ m, v2 ]"), None)

  test("of a page's lines the clearest; a page by its title"):
    val at = (w: String) => Place("https://a.b", w)
    val lines = Vector(at("W is the product W = F ⋅ s"), at("W = F s"), at("τ = Fr"))
    assertEquals(Written.clearest(lines), Some("W = F s"))
    assertEquals(Written.source("https://en.wikipedia.org/wiki/Work_(physics)"),
      "Work (physics) — Wikipedia (CC BY-SA 4.0)")
    assertEquals(Written.source("https://a.b/c"), "https://a.b/c")
