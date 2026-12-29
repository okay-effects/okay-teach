package okay.teach.equations

import okay.calc.{Dim, Quantity, Rational, Units}

/** a quantity as a person wrote it: the words, and what they are worth in SI */
final case class Said(words: String, quantity: Quantity)

/**
 * THE QUANTITIES A TEXT SAYS (specs/links.md §5), found by code: "30 kg", "5 м/с", "80 kilometres per hour".
 * A reader then chooses among them, and only among those of the dimension asked: "30 kg" is never a speed. Units are
 * known by the beginning of their word (its endings are many: метр, метра, метров), in English, Polish, Russian and
 * Ukrainian. A number with no unit known is a plain number.
 */
object Said:
  private val number = raw"\d{1,3}(?:[ \u00a0\u202f]\d{3})+\b(?:[.,]\d+)?|\d+(?:[.,]\d+)*".r
  private val symbols = Map(
    "кг" -> "kg", "г" -> "g", "т" -> "t", "м" -> "m", "км" -> "km", "см" -> "cm", "мм" -> "mm", "с" -> "s",
    "ч" -> "h", "год" -> "h", "мин" -> "min", "хв" -> "min", "н" -> "N", "кн" -> "kN", "па" -> "Pa", "кпа" -> "kPa",
    "мпа" -> "MPa", "дж" -> "J", "кдж" -> "kJ", "вт" -> "W", "квт" -> "kW", "sek" -> "s", "sec" -> "s", "secs" -> "s",
    "godz" -> "h", "hr" -> "h", "hrs" -> "h", "mins" -> "min", "kilo" -> "kg", "kilos" -> "kg", "кило" -> "kg",
    "kph" -> "km/h", "kmh" -> "km/h", "kgs" -> "kg")
  private val stems = Vector(
    "kilomet" -> "km", "киломе" -> "km", "кіломе" -> "km", "centimet" -> "cm", "centymet" -> "cm", "сантим" -> "cm",
    "millimet" -> "mm", "milimet" -> "mm", "миллим" -> "mm", "мілім" -> "mm", "metre" -> "m", "meter" -> "m",
    "metr" -> "m", "метр" -> "m", "kilogr" -> "kg", "килогр" -> "kg", "кілогр" -> "kg", "gram" -> "g", "грам" -> "g",
    "tonne" -> "t", "ton" -> "t", "тонн" -> "t", "second" -> "s", "sekund" -> "s", "секунд" -> "s", "minut" -> "min",
    "минут" -> "min", "хвилин" -> "min", "hour" -> "h", "godzin" -> "h", "час" -> "h", "годин" -> "h",
    "kilonewton" -> "kN", "newton" -> "N", "niuton" -> "N", "ньютон" -> "N", "kilopascal" -> "kPa",
    "kilopaskal" -> "kPa", "килопаскал" -> "kPa", "кілопаскал" -> "kPa", "pascal" -> "Pa", "paskal" -> "Pa",
    "паскал" -> "Pa", "kilojoul" -> "kJ", "joul" -> "J", "dżul" -> "J", "джоул" -> "J", "kilowat" -> "kW",
    "киловат" -> "kW", "кіловат" -> "kW", "watt" -> "W", "wat" -> "W", "ват" -> "W")
  private val per = Set("per", "a", "an", "на", "в", "за", "na")
  private val square = Vector("square", "sq", "kwadrat", "квадрат", "кв")

  private def isSquare(w: String) = square.exists(s => if s.length < 3 then w == s else w.startsWith(s))
  /** one word as a unit's symbol: "m/s", "км/ч", "метров", "m2" */
  private def symbol(word: String): Option[String] =
    val w = word.stripSuffix(".")
    def one(p: String): Option[String] =
      val base = p.replaceAll("(?:\\^?[23]|²|³)$", "")
      val power = p.drop(base.length).replace("^", "").replace("²", "2").replace("³", "3")
      val low = base.toLowerCase
      // a symbol as it is ("Pa", "N"), a letter of another alphabet, a word by its beginning
      val known = Option.when(base.nonEmpty && Units.parse(base).nonEmpty)(base).orElse(symbols.get(low))
        .orElse(stems.collectFirst { case (s, u) if low.startsWith(s) => u })
      known.map(k => if power.isEmpty then k else s"$k^$power")
    val parts = "[/*·⋅]|[^/*·⋅]+".r.findAllIn(w).toVector
    val read = parts.map(p =>
      if p == "/" then Some("/") else if "*·⋅".contains(p) then Some("*") else one(p))
    Option.when(w.nonEmpty && read.forall(_.nonEmpty))(read.flatten.mkString).filter(u => Units.parse(u).nonEmpty)

  /** the unit the words begin with, and how many of them it takes: the longest that is one */
  private def unit(words: Vector[String]): Option[(String, Int)] =
    val low = words.map(_.toLowerCase)
    def plain(i: Int): Option[(String, Int)] =
      if low.lift(i).exists(isSquare) then words.lift(i + 1).flatMap(symbol).map(u => (s"$u^2", 2))
      else words.lift(i).flatMap(symbol).map(u =>
        if low.lift(i + 1).exists(isSquare) then (s"$u^2", 2) else (u, 1))
    plain(0).map { (u, n) =>
      val over = if low.lift(n).exists(per) then plain(n + 1).map((d, k) => (s"$u/$d", n + 1 + k)) else None
      over.filter((x, _) => Units.parse(x).nonEmpty).getOrElse((u, n)) }

  /** `comma`: the unit is written in Cyrillic, where a comma is always of a fraction: 1,429 кг/м³ */
  private def value(t: String, comma: Boolean): Option[Rational] =
    val joined = t.replaceAll("[ \u00a0\u202f]", "")
    // 1,200 and 1.200.000 are thousands; 0,5 and 2.50 are fractions
    val plain = if !comma && joined.matches("[1-9]\\d{0,2}(?:,\\d{3})+(?:\\.\\d+)?") then joined.replace(",", "")
      else joined.replace(',', '.')
    Rational.parse(plain)

  def in(text: String): Vector[Said] =
    // a figure that goes on a word is no number: "cm2", "x0"; nor is a power: "m^3", "10^(-21)"
    val said = number.findAllMatchIn(text).toVector.filterNot(m => m.start > 0 &&
      (text(m.start - 1).isLetter || text.take(m.start).stripSuffix("-").stripSuffix("(").endsWith("^")))
    said.flatMap { m =>
      val after = text.substring(m.end).takeWhile(c => c != '\n' && c != ';' && c != '?' && c != '!').take(60)
      val glued = after.headOption.exists(c => c == '-' || c == '\u00a0')
      val words = (if glued then after.drop(1) else after).split("\\s+").toVector.filter(_.nonEmpty)
        .map(w => (w, w.replaceAll("[,.:)\"'»”]+$", "")))
      // the unit does not go past a comma: "30 kg, 5 m/s"
      val open = words.indexWhere((raw, w) => raw.length > w.length && !raw.endsWith(".")) match
        case -1 => words
        case i => words.take(i + 1)
      val of = unit(open.map(_._2))
      val comma = of.exists((_, n) => open.take(n).exists(_._2.exists(c => c >= 'а' && c <= 'я')))
      value(m.matched, comma).map { v =>
        of.flatMap((u, n) => Units.parse(u).map(s =>
          Said(s"${m.matched.trim} ${open.take(n).map(_._2).mkString(" ")}", Quantity(v * s.scale, s.dim))))
          .getOrElse(Said(m.matched.trim, Quantity(v, Dim.none))) } }.distinct
