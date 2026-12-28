package okay.teach.page

/** the page's own words, in its language */
final class Words(val lang: String):
  private def t(en: String, pl: String, ru: String, uk: String): String = lang match
    case "pl" => pl
    case "ru" => ru
    case "uk" => uk
    case _ => en

  val title = t("Ask in your own words", "Zapytaj własnymi słowami", "Спросите своими словами",
    "Запитайте своїми словами")
  val lead = t("The question is read by a small model in this page; the answer is computed by a formula, and every " +
    "formula stands with the place it was read at.",
    "Pytanie czyta mały model na tej stronie, a odpowiedź liczy wzór; przy każdym wzorze jest miejsce, z którego " +
      "pochodzi.",
    "Вопрос читает маленькая модель на этой странице, а ответ считает формула; у каждой формулы указано, откуда она " +
      "взята.",
    "Питання читає маленька модель на цій сторінці, а відповідь обчислює формула; біля кожної формули " +
      "вказано, звідки вона.")
  val question = t("Your question", "Twoje pytanie", "Ваш вопрос", "Ваше питання")
  val ask = t("Ask", "Zapytaj", "Спросить", "Запитати")
  val all = t("Choose what to compute", "Wybierz, co policzyć", "Выбрать, что посчитать", "Вибрати, що обчислити")
  def can(what: String) = t(s"It can find: $what.", s"Umie znaleźć: $what.", s"Умеет найти: $what.",
    s"Уміє знайти: $what.")
  val find = t("To find", "Szukane", "Найти", "Знайти")
  val from = t("From", "Z danych", "По данным", "За даними")
  val compute = t("Compute", "Policz", "Посчитать", "Обчислити")
  /** units in the letters of the page's language: `30 kg` is `30 кг` */
  def units(text: String): String =
    val cyrillic = Map("kg" -> "кг", "m" -> "м", "s" -> "с", "J" -> "Дж", "kJ" -> "кДж", "N" -> "Н", "W" -> "Вт",
      "Pa" -> "Па", "kPa" -> "кПа", "km" -> "км", "h" -> t("h", "h", "ч", "год"), "min" -> t("min", "min", "мин", "хв"))
    if lang != "ru" && lang != "uk" then text
    else "[A-Za-z]+".r.replaceAllIn(text, m => cyrillic.getOrElse(m.matched, m.matched))
  val examples = t("Example questions", "Przykładowe pytania", "Примеры вопросов", "Приклади питань")
  val solve = t("Solve", "Rozwiąż", "Решить", "Розв’язати")
  val moreExamples = t("More examples", "Więcej przykładów", "К примерам", "До прикладів")
  val examplesLoading = t("Loading the examples…", "Ładuję przykłady…", "Загружаю примеры…", "Завантажую приклади…")
  def examplesFailed(why: String) = t(s"The examples could not be loaded ($why).",
    s"Nie udało się załadować przykładów ($why).", s"Примеры не загрузились ($why).",
    s"Приклади не завантажилися ($why).")
  val again = t("Another question", "Inne pytanie", "Другой вопрос", "Інше питання")
  val wrong = t("It was understood wrongly", "Źle zrozumiane", "Понято неверно", "Зрозуміло неправильно")
  val understood = t("Understood", "Zrozumiane", "Понято", "Зрозуміло")
  val how = t("How it was computed", "Jak to policzono", "Как посчитано", "Як обчислено")
  val readAt = t("Where the formula was read", "Skąd wzór", "Откуда формула", "Звідки формула")
  val needed = t("What is still needed", "Czego brakuje", "Чего не хватает", "Чого не вистачає")
  val neededLead = t("Write the number with its unit, for example 5 km/h.",
    "Wpisz liczbę z jednostką, na przykład 5 km/h.",
    "Напишите число с единицей, например 5 км/ч.", "Напишіть число з одиницею, наприклад 5 км/год.")
  val badValue = t("not a number with a fitting unit", "to nie liczba z pasującą jednostką",
    "это не число с подходящей единицей", "це не число з відповідною одиницею")
  val none = t("None of the formulas here answers this. Below is everything this page can compute.",
    "Żaden z tutejszych wzorów na to nie odpowiada. Niżej wszystko, co ta strona umie policzyć.",
    "Ни одна из здешних формул на это не отвечает. Ниже всё, что умеет посчитать эта страница.",
    "Жодна з тутешніх формул на це не відповідає. Нижче все, що вміє обчислити ця сторінка.")
  val doubt = t("The model is not sure it understood the question: check what is under “Understood”.",
    "Model nie jest pewien, czy dobrze zrozumiał pytanie: sprawdź, co jest pod „Zrozumiane”.",
    "Модель не уверена, что поняла вопрос: проверьте, что написано под «Понято».",
    "Модель не впевнена, що зрозуміла питання: перевірте, що написано під «Зрозуміло».")
  def cannot(why: String) = t(s"This cannot be computed: $why", s"Tego nie da się policzyć: $why",
    s"Это нельзя посчитать: $why", s"Це не можна обчислити: $why")
  def taken(what: String) = t(s"$what was not said: Earth's, 9.81 m/s², is taken.",
    s"$what: nie podano, przyjęto ziemskie 9,81 m/s².", s"$what: не сказано, взято земное 9,81 м/с².",
    s"$what: не сказано, взято земне 9,81 м/с².")
  def failed(why: String) = t(s"The model could not run here ($why). Choose what to compute from the list.",
    s"Model nie mógł tu zadziałać ($why). Wybierz z listy, co policzyć.",
    s"Модель не смогла здесь работать ($why). Выберите из списка, что посчитать.",
    s"Модель не змогла тут працювати ($why). Виберіть зі списку, що обчислити.")
  val loading = t("The model that reads questions is loading. The first time it is downloaded (about 320 MB), then " +
    "it is read from this device. Nothing you write leaves the page.",
    "Ładuje się model, który czyta pytania. Za pierwszym razem jest pobierany (ok. 320 MB), potem czytany z " +
      "urządzenia. Nic, co napiszesz, nie opuszcza strony.",
    "Загружается модель, которая читает вопросы. В первый раз она скачивается (около 320 МБ), потом читается с " +
      "устройства. Ничего из написанного не покидает страницу.",
    "Завантажується модель, яка читає питання. Уперше вона завантажується (близько 320 МБ), потім читається з " +
      "пристрою. Нічого з написаного не залишає сторінку.")
  val placing = t("Placing the model on this device's GPU…", "Umieszczam model w GPU urządzenia…",
    "Размещаю модель в GPU устройства…", "Розміщую модель у GPU пристрою…")
  val reading = t("The model is reading your question…", "Model czyta twoje pytanie…", "Модель читает ваш вопрос…",
    "Модель читає ваше питання…")
  def megabytes(d: Long, a: Long) = t(s"$d of $a MB", s"$d z $a MB", s"$d из $a МБ", s"$d з $a МБ")
