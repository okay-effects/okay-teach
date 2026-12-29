package okay.teach

/** a quantity books speak of: its name in a formula, its unit, the letters it is usual to write it by, and in each
 * language what it is called and the beginnings of its words (their endings are many) */
final case class Known(name: String, unit: String, letters: Set[String], called: Map[String, String],
    stems: Vector[Vector[String]], usual: Option[String] = None)

/** THE QUANTITIES A READER BY CODE KNOWS (specs/solvers.md §3): what "сила F" or "m is the mass" speak of. Data: a line
 * each, `name | unit | letters | en | pl | ru | uk`; a language's words `name: stems; other stems`, the stems the name
 * itself where none are written */
object Lexicon:
  private val lines = """
    |kinetic_energy | J | E_k E_K E_kin K KE Ek T | kinetic energy | energia kinetyczna: energi kinetyczn | кинетическая энергия: кинетическ энерги | кінетична енергія: кінетичн енергі
    |potential_energy | J | E_p E_P E_pot E_g U PE Ep V | potential energy: potential energ; gravitational potential energ; gravitational energ | energia potencjalna: energi potencjaln | потенциальная энергия: потенциальн энерги | потенціальна енергія: потенціальн енергі
    |energy | J | E U | energy: energ | energia: energi | энергия: энерги | енергія: енергі
    |work | J | W A | work: work done; work | praca: prac | работа: работ | робота: робот
    |heat | J | Q | heat: heat; heat energy | ciepło: ciepł | количество теплоты: количеств теплот; теплот | кількість теплоти: кількіст теплот; теплот
    |power | W | P N | power | moc: moc | мощность: мощност | потужність: потужніст
    |force | N | F | force: force; net force; normal force; resultant force; weight | siła: sił | сила: сил | сила: сил
    |pressure | Pa | p P | pressure | ciśnienie: ciśnieni | давление: давлени | тиск: тиск
    |mass | kg | m M | mass | masa: mas | масса: масс | маса: мас
    |density | kg/m^3 | ρ | density: density; mass density | gęstość: gęstoś | плотность: плотност | густина: густин
    |volume | m^3 | V | volume | objętość: objętoś | объём: объём; объем | об’єм: об’єм; об'єм
    |area | m^2 | A S | area: area; surface area; cross-sectional area | pole powierzchni: pol powierzchni; powierzchni | площадь: площад | площа: площ
    |gravity | m/s^2 | g | gravity: gravitational acceleration; acceleration due to gravity; acceleration of gravity; gravitational field strength; gravity; acceleration of free fall | przyspieszenie ziemskie: przyspieszeni ziemski; przyspieszeni grawitacyjn | ускорение свободного падения: ускорени свободн падени | прискорення вільного падіння: прискоренн вільн падінн
    |acceleration | m/s^2 | a | acceleration | przyspieszenie: przyspieszeni | ускорение: ускорени | прискорення: прискоренн
    |velocity | m/s | v u V | velocity: velocit | prędkość: prędkoś | скорость: скорост | швидкість: швидкіст
    |light_speed | m/s | c | speed of light: speed of light; velocity of light; light speed | prędkość światła: prędkoś światł | скорость света: скорост свет | швидкість світла: швидкіст світл
    |speed | m/s | v u | speed: speed | szybkość: szybkoś | скорость: быстрот | швидкість: шпаркіст
    |distance | m | d s x r l | distance: distance; displacement; position; path length | droga: drog; odległoś; przemieszczeni | расстояние: расстояни; путь; пути; перемещени; координат | відстань: відстан; шлях; переміщенн
    |height | m | h y H | height: height; depth; altitude | wysokość: wysokoś; głębokoś | высота: высот; глубин | висота: висот; глибин
    |length | m | l L | length | długość: długoś | длина: длин | довжина: довжин
    |radius | m | r R | radius: radius; radii | promień: promie | радиус: радиус | радіус: радіус
    |wavelength | m | λ | wavelength: wavelength; wave length | długość fali: długoś fal | длина волны: длин волн | довжина хвилі: довжин хвил
    |time | s | t T | time: time; time interval; duration; elapsed time | czas: czas | время: врем | час: час
    |period | s | T | period | okres: okres | период: период | період: період
    |frequency | Hz | f ν | frequency: frequenc | częstotliwość: częstotliwoś | частота: частот | частота: частот
    |momentum | kg*m/s | p | momentum | pęd: pęd | импульс: импульс | імпульс: імпульс
    |impulse | kg*m/s | J I | impulse | popęd: popęd | импульс силы: импульс сил | імпульс сили: імпульс сил
    |spring_constant | N/m | k | spring constant: spring constant; stiffness; force constant | współczynnik sprężystości: współczynnik sprężystoś; stał sprężystoś | жёсткость: жёсткост; жесткост | жорсткість: жорсткіст
    |voltage | V | V U E | voltage: voltage; potential difference; electromotive force | napięcie: napięci | напряжение: напряжени | напруга: напруг
    |current | A | I i | current: current; electric current | natężenie prądu: natężeni prąd; prąd | сила тока: сил ток; ток | сила струму: сил струм; струм
    |resistance | ohm | R r | resistance: resistance | opór: opór; opor | сопротивление: сопротивлени | опір: опір; опор
    |charge | C | Q q | charge: charge; electric charge | ładunek: ładun | заряд: заряд | заряд: заряд
    |electric_field | V/m | E | electric field: electric field | natężenie pola: natężeni pol elektr | напряжённость поля: напряжённост; напряженност | напруженість поля: напруженіст
    |temperature | K | T | temperature: temperature; absolute temperature | temperatura: temperatur | температура: температур | температура: температур
    |heat_capacity | J/kg/K | c | specific heat: specific heat capacity; specific heat | ciepło właściwe: ciepł właściw | удельная теплоёмкость: удельн теплоёмкост; удельн теплоемкост | питома теплоємність: питом теплоємніст
    |latent_heat | J/kg | L | latent heat: latent heat; specific latent heat | ciepło przemiany: ciepł przemian; ciepł topnieni; ciepł parowani | удельная теплота: удельн теплот | питома теплота: питом теплот
    |amount | mol | n | amount of substance: amount of substance; number of moles | liczność materii: licznoś | количество вещества: количеств веществ | кількість речовини: кількіст речовин
    |molar_mass | kg/mol | M | molar mass | masa molowa: mas molow | молярная масса: молярн масс | молярна маса: молярн мас
    |efficiency | 1 | η | efficiency: efficienc | sprawność: sprawnoś | КПД: кпд; коэффициент полезн действи | ККД: ккд
    |friction_coefficient | 1 | μ µ | coefficient of friction: coefficient of friction; friction coefficient; coefficient of kinetic friction; coefficient of static friction | współczynnik tarcia: współczynnik tarci | коэффициент трения: коэффициент трени | коефіцієнт тертя: коефіцієнт терт
    |flow_rate | m^3/s | Q | flow rate: flow rate; volume flow rate; volumetric flow rate; discharge | przepływ: przepływ | расход: расход | витрата: витрат
    |""".stripMargin
  private val languages = Vector("en", "pl", "ru", "uk")

  val all: Vector[Known] = lines.linesIterator.map(_.trim).filter(_.nonEmpty).map { l =>
    val cells = l.split("\\|").map(_.trim)
    val words = languages.zip(cells.drop(3)).map { (lang, c) =>
      val (called, stems) = c.span(_ != ':')
      (lang, called.trim, (if stems.isEmpty then called else stems.drop(1)).split(";").toVector
        .map(_.trim.toLowerCase.split(" ").toVector)) }
    Known(cells(0), cells(1), cells(2).split(" ").toSet, words.map(w => w._1 -> w._2).toMap, words.flatMap(_._3),
      Map("gravity" -> "9.81 m/s^2", "light_speed" -> "299792458 m/s").get(cells(0))) }.toVector
  def of(name: String): Option[Known] = all.find(_.name == name)

  private val byFirst: Map[String, Vector[(Vector[String], Known)]] =
    (for k <- all; s <- k.stems yield s -> k).groupBy(_._1.head.take(2)).view.mapValues(_.sortBy(-_._1.size)).toMap
  /** a word begins with a stem, and does not go on into another word: "timer", "powerful" */
  private def fits(word: String, stem: String) = word.startsWith(stem) && {
    val ending = word.drop(stem.length)
    ending.isEmpty || (if stem.last < 128 && ending.forall(_ < 128) then endings(ending) else ending.length <= 4) }
  // English endings, and Polish ones of plain letters
  private val endings = Set("s", "y", "ies", "es", "a", "e", "i", "ia", "ie", "iem", "om", "ami", "ach", "u", "em", "owi",
    "ze", "ej", "nej", "na", "ne", "nego", "iej", "k", "ku", "kiem", "cie", "ny")

  /** the quantity named by the words from here on, and how many of them: the longest name wins */
  def at(words: Int => Option[String]): Option[(Known, Int)] = words(0).map(_.toLowerCase).filter(_.length > 2)
    .flatMap(w => byFirst.getOrElse(w.take(2), Vector.empty).collectFirst {
      case (stems, k) if stems.indices.forall(i => words(i).exists(x => fits(x.toLowerCase, stems(i)))) =>
        (k, stems.size) })
