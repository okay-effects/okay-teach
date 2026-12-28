/** okay-teach: a small model taught a domain — a space of meanings (okay-frames), questions a teacher writes,
 * kept only when the laws reach their meaning, a LoRA on a small model, a calibrated bar; and a teacher that writes
 * Datalog rules by choices, judged (specs/teach.md) */
import sbtcrossproject.CrossPlugin.autoImport.{crossProject, CrossType}

ThisBuild / organization := "io.github.okay-effects"
ThisBuild / scalaVersion := "3.3.8"
ThisBuild / version := "0.1.0"
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature", "-Wunused:all", "-Werror")
ThisBuild / homepage := Some(url("https://github.com/okay-effects/okay-teach"))
ThisBuild / licenses := List("Apache-2.0" -> url("https://www.apache.org/licenses/LICENSE-2.0.txt"))
ThisBuild / versionScheme := Some("early-semver")
ThisBuild / resolvers ++= Seq("okay-scala" at "https://okay-effects.github.io/okay-scala/maven",
  "okay-simple" at "https://okay-effects.github.io/okay-simple/maven",
  "okay-frames" at "https://okay-effects.github.io/okay-frames/maven",
  "okay-datalog" at "https://okay-effects.github.io/okay-datalog/maven",
  "okay-llm" at "https://okay-effects.github.io/okay-llm/maven",
  "okay-calc" at "https://okay-effects.github.io/okay-calc/maven",
  "mlx-scala" at "https://sergey-scherbina.github.io/mlx-scala/maven")
/** RELEASES, ON GITHUB PAGES: `sbt publish` writes into `target/pages-maven/` */
val pagesRepository = settingKey[File]("the Maven repository a release is written to, for GitHub Pages")
ThisBuild / pagesRepository := (ThisBuild / baseDirectory).value / "target" / "pages-maven"
ThisBuild / publishTo := Some(MavenCache("pages", (ThisBuild / pagesRepository).value))
ThisBuild / Compile / packageDoc / publishArtifact := false

val munit = Def.setting("org.scalameta" %%% "munit" % "1.2.3" % Test)

/** THE TOOLS, no device: domains, the reading (calibrated), the teacher's questions and their filter, the bar,
 * the rule space and its teacher — programs over okay-llm's effects (`Read`, `Llm`); the JVM and Scala.js */
lazy val core = crossProject(JVMPlatform, JSPlatform).crossType(CrossType.Pure).in(file("core")).dependsOn(equations)
  .settings(name := "okay-teach",
    libraryDependencies ++= Seq("io.github.okay-effects" %%% "okay-frames" % "0.1.0",
      "io.github.okay-effects" %%% "okay-datalog" % "0.1.0",
      "io.github.okay-effects" %%% "okay-llm-read" % "0.1.0", munit.value))

/** THE EQUATIONS ENGINE (specs/equations.md): quantities, laws as data, the solver — no dependency; JVM and Scala.js */
lazy val equations = crossProject(JVMPlatform, JSPlatform).crossType(CrossType.Pure).in(file("equations"))
  .settings(name := "okay-teach-equations",
    libraryDependencies ++= Seq("io.github.okay-effects" %%% "okay-calc" % "0.1.0", munit.value))

/** ON APPLE'S GPU: the reading answered by okay-llm's Qwen3 on MLX (the page's numbers), a LoRA trained on the
 * examples (mlx-scala), the teacher over HTTP (okay-llm's `HttpBackend`) */
val mlxNativeLib =
  sys.env.get("MLX_SCALA_LIB").map(file).getOrElse(file("../mlx-scala/native-lib/out/lib")).getCanonicalFile
lazy val mlx = (project in file("mlx")).dependsOn(core.jvm)
  .settings(name := "okay-teach-mlx",
    libraryDependencies ++= Seq("io.github.okay-effects" %% "okay-llm-qwen-mlx" % "0.1.0",
      "io.github.sergey-scherbina" %% "mlx-scala-llm" % "0.1.0", munit.value),
    fork := true, run / baseDirectory := (ThisBuild / baseDirectory).value,
    javaOptions ++= Seq("--enable-native-access=ALL-UNNAMED", s"-Dokm.lib=$mlxNativeLib/libokm.dylib", "-Xss16m"))

/** LITERATURE BY ITS LINKS (specs/links.md): a page or a PDF into passages of plain text, its formulas whole */
lazy val sources = (project in file("sources")).dependsOn(core.jvm)
  .settings(name := "okay-teach-sources", publish / skip := true,
    libraryDependencies ++= Seq("org.jsoup" % "jsoup" % "1.24.1", "org.apache.pdfbox" % "pdfbox" % "3.0.5", munit.value),
    fork := true, run / baseDirectory := (ThisBuild / baseDirectory).value)

/** THE PAGE OF ANY LAWS (specs/links.md §6): one program on okay-ui; the laws, where they were read and the taught
 * reader come as data beside it */
lazy val pageJS = page.js
lazy val page = crossProject(JVMPlatform, JSPlatform).crossType(CrossType.Full).in(file("page")).dependsOn(core)
  .settings(name := "okay-teach-page", publish / skip := true,
    resolvers ++= Seq("okay-faces" at "https://okay-effects.github.io/okay-faces/maven",
      "okay-http" at "https://okay-effects.github.io/okay-http/maven",
      "okay-ui" at "https://okay-effects.github.io/okay-ui/maven"),
    libraryDependencies ++= Seq("io.github.okay-effects" %%% "okay-ui" % "0.1.0", munit.value))
  .jsSettings(libraryDependencies += "io.github.okay-effects" %%% "okay-llm-qwen-browser" % "0.1.0",
    scalaJSUseMainModuleInitializer := true, Compile / mainClass := Some("okay.teach.page.InTheBrowser"))

/** `sbt -Dpage.data=<dir> web`: the page in page/js/target/web — the program and what the directory holds (laws.json,
 * and reader.json with its adapter when a reader is taught) */
val web = taskKey[File]("the page, with the data of -Dpage.data, or the first domain's")
/** `sbt publishSite`: the page of the first domain, built from a clean tree, pushed to gh-pages. The reader's adapter
 * is not committed: `reader.json` names it by its content, and only that file is published */
val publishSite = taskKey[Unit]("build the page and push it to gh-pages")

lazy val root = (project in file("."))
  .aggregate(equations.jvm, equations.js, core.jvm, core.js, mlx, domains, sources, page.jvm, page.js)
  .settings(web := {
    val linked = (pageJS / Compile / fullLinkJS).value.data.publicModules.head.jsFileName
    val from = (pageJS / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value / linked
    val out = (pageJS / target).value / "web"
    IO.delete(out)
    IO.copyDirectory((ThisBuild / baseDirectory).value / "page" / "web", out)
    IO.copyDirectory(sys.props.get("page.data").fold((ThisBuild / baseDirectory).value / "page" / "data" / "formulas")(
      file), out)
    // the script named by its content: a page reloaded after a publish never runs an old one
    val hash = Hash.toHex(Hash(from)).take(12)
    IO.copyFile(from, out / s"main-$hash.js")
    IO.write(out / "index.html", IO.read(out / "index.html").replace("main.js", s"main-$hash.js"))
    out
  },
  publishSite := {
    import scala.sys.process._
    val base = (ThisBuild / baseDirectory).value
    def out(args: String*): String = Process("git" +: args, base).!!.trim
    if (out("status", "--porcelain").nonEmpty) sys.error("publishSite: commit first, the page is built from that")
    if (sys.props.contains("page.data")) sys.error("publishSite: publishes page/data/formulas, not -Dpage.data")
    val page = web.value
    val named = "reader-([0-9a-f]{12})\\.safetensors".r.findAllMatchIn(IO.read(page / "reader.json")).map(m =>
      (m.matched, m.group(1))).toSet
    val adapters = IO.listFiles(page).filter(_.getName.endsWith(".safetensors")).toSeq
    if (adapters.map(_.getName).toSet != named.map(_._1)) sys.error("publishSite: not the adapter reader.json names")
    adapters.foreach { a =>
      val hash = java.security.MessageDigest.getInstance("SHA-256").digest(IO.readBytes(a)).take(6)
        .map(b => f"${b & 0xff}%02x").mkString
      if (!a.getName.contains(hash)) sys.error(s"publishSite: ${a.getName} holds something else ($hash)")
    }
    val repo = target.value / "gh-pages"
    def git(args: String*): Unit = if (Process("git" +: args, repo).! != 0) sys.error(s"git ${args.mkString(" ")}")
    val origin = out("remote", "get-url", "origin")
    IO.delete(repo)
    if (Process(Seq("git", "clone", "-q", "--depth", "1", "--branch", "gh-pages", origin, repo.getPath)).! != 0) {
      IO.createDirectory(repo)
      git("init", "-q"); git("checkout", "-q", "--orphan", "gh-pages"); git("remote", "add", "origin", origin)
    }
    IO.listFiles(repo).filterNot(f => f.getName == ".git" || f.getName == "maven").foreach(IO.delete)
    IO.copyDirectory(page, repo)
    IO.touch(repo / ".nojekyll")
    git("add", "-A")
    if (Process(Seq("git", "diff", "--cached", "--quiet"), repo).! != 0) {
      git("commit", "-q", "-m", s"the page at ${out("rev-parse", "--short", "HEAD")}")
      git("push", "-q", "origin", "gh-pages")
    }
    streams.value.log.info("published: https://okay-effects.github.io/okay-teach/")
  },
    publish / skip := true)

/** THE DOMAINS TAUGHT, and the command `teach` (write, train, read): okay-tax's rules first */
lazy val domains = (project in file("domains")).dependsOn(mlx)
  .settings(name := "okay-teach-domains", publish / skip := true,
    resolvers ++= Seq("okay-tax" at "https://okay-effects.github.io/okay-tax/maven",
      "okay-study" at "https://okay-effects.github.io/okay-study/maven",
      "okay-mcp" at "https://okay-effects.github.io/okay-mcp/maven"),
    libraryDependencies ++= Seq("io.github.okay-effects" %% "okay-tax-core" % "0.1.0",
      "io.github.okay-effects" %% "okay-study" % "0.1.0",
      // the model's door: the tools over MCP (okay-mcp, on okay-simple's machine)
      "io.github.okay-effects" %% "okay-mcp" % "0.1.0", munit.value),
    Test / fork := true, Test / baseDirectory := (ThisBuild / baseDirectory).value,
    fork := true, run / baseDirectory := (ThisBuild / baseDirectory).value,
    javaOptions ++= Seq("--enable-native-access=ALL-UNNAMED", s"-Dokm.lib=$mlxNativeLib/libokm.dylib", "-Xss16m"))
