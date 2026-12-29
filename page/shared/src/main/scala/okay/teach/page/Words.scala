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
  def taken(what: String, value: String) = t(s"$what was not said: the usual $value is taken.",
    s"$what: nie podano, przyjęto zwykłe $value.", s"$what: не сказано, взято обычное $value.",
    s"$what: не сказано, взято звичайне $value.")

  // a book or an article read into solvers
  val learn = t("Read a book or an article", "Przeczytaj książkę lub artykuł", "Прочитать книгу или статью",
    "Прочитати книгу або статтю")
  val books = t("What was read on this device", "Przeczytane na tym urządzeniu", "Прочитано на этом устройстве",
    "Прочитано на цьому пристрої")
  val learnLead = t("The formulas of the text become solvers: each has a name, its values with units, and computes " +
    "whichever value you leave out. The text is read on this device and is sent nowhere.",
    "Wzory z tekstu stają się rozwiązywaczami: każdy ma nazwę, wartości z jednostkami i liczy tę wartość, której " +
      "brakuje. Tekst jest czytany na tym urządzeniu i nigdzie nie jest wysyłany.",
    "Формулы из текста становятся решателями: у каждого есть имя, величины с единицами, и считает он ту величину, " +
      "которой не хватает. Текст читается на этом устройстве и никуда не отправляется.",
    "Формули з тексту стають розв’язувачами: кожен має назву, величини з одиницями й обчислює ту величину, якої " +
      "бракує. Текст читається на цьому пристрої й нікуди не надсилається.")
  val link = t("Link to an article of Wikipedia or Wikibooks", "Link do artykułu Wikipedii lub Wikibooks",
    "Ссылка на статью Википедии или Викиучебника", "Посилання на статтю Вікіпедії або Вікіпідручника")
  val text = t("Or the text itself, pasted, or a file (txt, md, html)",
    "Albo sam tekst, wklejony, albo plik (txt, md, html)", "Или сам текст: вставьте его или выберите файл " +
      "(txt, md, html)", "Або сам текст: вставте його або виберіть файл (txt, md, html)")
  val read = t("Read", "Przeczytaj", "Прочитать", "Прочитати")
  val nothingGiven = t("Give a link or a text.", "Podaj link albo tekst.", "Дайте ссылку или текст.",
    "Дайте посилання або текст.")
  val learning = t("Reading the text…", "Czytam tekst…", "Читаю текст…", "Читаю текст…")
  val yourText = t("Your text", "Twój tekst", "Ваш текст", "Ваш текст")
  val pdf = t("A PDF is not read here: open it, copy its text and paste it.",
    "PDF nie jest tu czytany: otwórz go, skopiuj tekst i wklej.",
    "PDF здесь не читается: откройте его, скопируйте текст и вставьте.",
    "PDF тут не читається: відкрийте його, скопіюйте текст і вставте.")
  def notFetched(why: String) = t(s"The link could not be read from this page ($why). Most sites do not allow it: " +
    "open the article, copy its text and paste it.",
    s"Nie udało się przeczytać linku z tej strony ($why). Większość witryn na to nie pozwala: otwórz artykuł, " +
      "skopiuj tekst i wklej.",
    s"Ссылку не удалось прочитать с этой страницы ($why). Большинство сайтов этого не разрешают: откройте статью, " +
      "скопируйте текст и вставьте.",
    s"Посилання не вдалося прочитати з цієї сторінки ($why). Більшість сайтів цього не дозволяють: відкрийте " +
      "статтю, скопіюйте текст і вставте.")
  def badBook(why: String) = t(s"This is not in the language of solvers: $why",
    s"To nie jest język rozwiązywaczy: $why",
    s"Это не язык решателей: $why", s"Це не мова розв’язувачів: $why")
  def noLaws(title: String) = t(s"$title: no formula here became a solver.",
    s"$title: żaden wzór nie stał się rozwiązywaczem.", s"$title: ни одна формула не стала решателем.",
    s"$title: жодна формула не стала розв’язувачем.")
  def solvers(n: Int) = t(s"Solvers: $n", s"Rozwiązywacze: $n", s"Решателей: $n", s"Розв’язувачів: $n")
  // a book by its text
  val readIt = t("Let the model read the question and compute", "Niech model przeczyta pytanie i policzy",
    "Пусть модель прочитает вопрос и посчитает", "Хай модель прочитає питання й порахує")
  val about = t("Solvers near this question", "Rozwiązywacze bliskie pytaniu", "Решатели, близкие к вопросу",
    "Розв’язувачі, близькі до питання")
  val passage = t("A passage of the text", "Fragment tekstu", "Место в тексте", "Місце в тексті")
  val whole = t("The whole passage", "Cały fragment", "Весь отрывок", "Увесь уривок")
  def related(ws: String) = t(s"Words that stand beside these in the text: $ws",
    s"Słowa, które w tekście stoją obok: $ws", s"Слова, которые в тексте стоят рядом: $ws",
    s"Слова, які в тексті стоять поруч: $ws")
  val notFound = t("The text has none of these words. Try others.", "W tekście nie ma tych słów. Spróbuj innych.",
    "В тексте нет этих слов. Попробуйте другие.", "У тексті немає цих слів. Спробуйте інші.")
  val onlyText = t("There is no formula here that became a solver, but the text can be searched.",
    "Żaden wzór nie stał się tu rozwiązywaczem, ale tekst można przeszukiwać.",
    "Здесь ни одна формула не стала решателем, но по тексту можно искать.",
    "Тут жодна формула не стала розв’язувачем, але в тексті можна шукати.")
  val notKept = t("This device did not let the page keep the text: only its solvers are kept.",
    "Urządzenie nie pozwoliło zachować tekstu: zachowano tylko rozwiązywacze.",
    "Устройство не дало странице сохранить текст: сохранены только решатели.",
    "Пристрій не дав сторінці зберегти текст: збережено лише розв’язувачі.")
  val bookSays = t("The text says", "W tekście jest", "В тексте сказано", "У тексті сказано")
  val forModelFound = t("Your question with the solvers and the passages found for it. Paste it into a chat with any " +
    "language model; if it answers with a program, “Write a program” runs it.",
    "Twoje pytanie z rozwiązywaczami i fragmentami, które do niego pasują. Wklej to do rozmowy z dowolnym modelem " +
      "językowym; jeśli odpowie programem, uruchomi go „Napisz program”.",
    "Ваш вопрос вместе с найденными для него решателями и отрывками. Вставьте это в чат с любой языковой моделью; " +
      "если она ответит программой, её выполнит «Написать программу».",
    "Ваше питання разом зі знайденими для нього розв’язувачами й уривками. Вставте це в чат із будь-якою мовною " +
      "моделлю; якщо вона відповість програмою, її виконає «Написати програму».")
  val solver = t("Solver", "Rozwiązywacz", "Решатель", "Розв’язувач")
  val checked = t("Checked", "Sprawdzenie", "Проверка", "Перевірка")
  val proved = t("by the text's own numbers", "liczbami z tekstu", "числами самого текста", "числами самого тексту")
  val fits = t("units agree; compare with the text", "jednostki się zgadzają; porównaj z tekstem",
    "единицы сходятся; сверьте с текстом", "одиниці сходяться; звірте з текстом")
  val fitsLead = t("Only the units of this formula were checked. What its letters mean was taken from the text by a " +
    "program: compare it with the words below.",
    "Sprawdzono tylko jednostki tego wzoru. Znaczenie liter odczytał z tekstu program: porównaj je ze słowami poniżej.",
    "У этой формулы проверены только единицы. Что значат её буквы, взяла из текста программа: сверьте с выдержкой " +
      "ниже.",
    "У цій формулі перевірено лише одиниці. Що означають її літери, взяла з тексту програма: звірте з уривком нижче.")
  def provedBy(words: String) = t(s"It gives the text's own numbers: $words", s"Daje liczby z tekstu: $words",
    s"Даёт числа самого текста: $words", s"Дає числа самого тексту: $words")
  val formula = t("Formula", "Wzór", "Формула", "Формула")
  val values = t("Values", "Wartości", "Величины", "Величини")
  def usually(value: String) = t(s"usually $value", s"zwykle $value", s"обычно $value", s"зазвичай $value")
  val findWhich = t("Press what you want to find.", "Naciśnij, co chcesz znaleźć.", "Нажмите, что нужно найти.",
    "Натисніть, що потрібно знайти.")
  def refused(n: Int) = t(s"Not taken: $n, and why", s"Niewzięte: $n, i dlaczego", s"Не взято: $n, и почему",
    s"Не взято: $n, і чому")
  val program = t("Write a program", "Napisz program", "Написать программу", "Написати програму")
  val programLead = t("Each line performs a solver and names its answer; leave out the value to be found. Write " +
    "`ask` for a value to be asked of you.",
    "Każda linia wywołuje rozwiązywacz i nazywa jego odpowiedź; pomiń wartość, której szukasz. `ask` oznacza, że " +
      "strona o nią zapyta.",
    "Каждая строка вызывает решатель и даёт имя его ответу; пропустите величину, которую ищете. Вместо значения " +
      "можно написать `ask`: тогда страница спросит его у вас.",
    "Кожен рядок викликає розв’язувач і дає ім’я його відповіді; пропустіть величину, яку шукаєте. Замість значення " +
      "можна написати `ask`: тоді сторінка запитає його у вас.")
  val run = t("Run", "Uruchom", "Выполнить", "Виконати")
  val answer = t("Answer", "Odpowiedź", "Ответ", "Відповідь")
  val forModel = t("For a language model", "Dla modelu językowego", "Для языковой модели", "Для мовної моделі")
  val forModelLead = t("Paste this into a chat with any language model, then your question: it answers with a " +
    "program, and “Write a program” here runs it.",
    "Wklej to do rozmowy z dowolnym modelem językowym, a potem pytanie: odpowie programem, który uruchomisz tutaj " +
      "przez „Napisz program”.",
    "Вставьте это в чат с любой языковой моделью, а за ним свой вопрос: она ответит программой, а выполнит её " +
      "«Написать программу» на этой странице.",
    "Вставте це в чат із будь-якою мовною моделлю, а за ним своє питання: вона відповість програмою, а виконає її " +
      "«Написати програму» на цій сторінці.")
  val asText = t("The solvers as text", "Rozwiązywacze jako tekst", "Решатели текстом", "Розв’язувачі текстом")
  val asTextLead = t("The whole book in the language of solvers. It can be corrected and read here again, as any text.",
    "Cała książka w języku rozwiązywaczy. Można ją poprawić i przeczytać tu ponownie, jak każdy tekst.",
    "Вся книга на языке решателей. Её можно поправить и прочитать здесь снова, как любой текст.",
    "Уся книга мовою розв’язувачів. Її можна виправити й прочитати тут знову, як будь-який текст.")
  val copy = t("Copy", "Kopiuj", "Скопировать", "Скопіювати")
  val copied = t("Copied.", "Skopiowano.", "Скопировано.", "Скопійовано.")
  val notCopied = t("This browser does not let the page copy: select the text and copy it.",
    "Ta przeglądarka nie pozwala stronie kopiować: zaznacz tekst i skopiuj go.",
    "Этот браузер не даёт странице копировать: выделите текст и скопируйте.",
    "Цей браузер не дає сторінці копіювати: виділіть текст і скопіюйте.")
  val remove = t("Remove from this device", "Usuń z tego urządzenia", "Убрать с этого устройства",
    "Прибрати з цього пристрою")
  val back = t("Back", "Wstecz", "Назад", "Назад")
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
