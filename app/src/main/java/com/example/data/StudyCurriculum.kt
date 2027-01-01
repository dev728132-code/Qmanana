package com.example.data

/**
 * Local CBSE curriculum outlines (Classes 6-12), practice MCQs, and flashcards.
 * Note: Written as concise concept study aids without fabricated textbook page citations.
 */
object StudyCurriculum {

    val classLevels = listOf(6, 7, 8, 9, 10, 11, 12)

    fun subjectsForClass(classLevel: Int): List<String> = when {
        classLevel <= 8 -> listOf("Mathematics", "Science", "Social Science", "English")
        classLevel <= 10 -> listOf("Mathematics", "Science", "Social Science", "English", "Computer Applications")
        else -> listOf("Mathematics", "Physics", "Chemistry", "Computer Science", "English")
    }

    val allChapters: List<StudyChapter> = listOf(
        // Class 6-8 Highlights
        StudyChapter("c6_m1", 6, "Mathematics", "Patterns & Whole Numbers", "Explore natural numbers, place value, properties of addition, and visual number sequences.", listOf("Commutative & associative properties", "Factor pairs and prime numbers", "Number line estimation")),
        StudyChapter("c6_s1", 6, "Science", "Components of Food & Nutrition", "Understand carbohydrates, proteins, fats, vitamins, minerals, and balanced diets.", listOf("Macronutrients vs micronutrients", "Simple starch and protein tests", "Deficiency awareness")),
        StudyChapter("c6_ss1", 6, "Social Science", "Globe: Latitudes & Longitudes", "Learn how coordinates, equator, and time zones help locate places on Earth.", listOf("Important parallels of latitude", "Prime meridian and IST", "Heat zones overview")),
        StudyChapter("c6_e1", 6, "English", "Sentence Structure & Reading", "Identify subject, predicate, main idea, and supporting evidence in short passages.", listOf("Active reading notes", "Parts of speech review", "Paragraph cohesion")),

        StudyChapter("c7_m1", 7, "Mathematics", "Integers & Rational Numbers", "Operate confidently with negative numbers, fractions, and number-line rules.", listOf("Sign rules for multiplication", "Distributive shortcut", "Comparing fractions")),
        StudyChapter("c7_s1", 7, "Science", "Heat & Thermal Transfer", "Compare conduction, convection, and radiation in everyday objects.", listOf("Temperature scales", "Conductors vs insulators", "Sea breeze and land breeze")),
        StudyChapter("c7_ss1", 7, "Social Science", "Inside Our Earth & Environment", "Study Earth's layers, rock cycle, and how natural and human environments interact.", listOf("Crust, mantle, and core", "Igneous, sedimentary, metamorphic rocks", "Ecosystem balance")),
        StudyChapter("c7_e1", 7, "English", "Grammar & Summary Writing", "Practice concise paraphrasing, verb tenses, and formal letter layout.", listOf("Consistent tense usage", "Identifying central themes", "Clear topic sentences")),

        StudyChapter("c8_m1", 8, "Mathematics", "Linear Equations in One Variable", "Translate word problems into equations and isolate the unknown step by step.", listOf("Balance method for both sides", "Cross-multiplication basics", "Checking solutions by substitution")),
        StudyChapter("c8_s1", 8, "Science", "Force, Pressure & Friction", "Examine contact and non-contact forces, pressure formula (P = F/A), and friction effects.", listOf("Balanced vs unbalanced forces", "Fluid pressure principles", "Reducing unwanted friction")),
        StudyChapter("c8_ss1", 8, "Social Science", "Resources & Sustainable Use", "Classify natural, human-made, and human resources with conservation habits.", listOf("Renewable vs non-renewable", "Reduce, reuse, recycle", "Civic responsibility")),
        StudyChapter("c8_e1", 8, "English", "Active & Passive Voice", "Transform sentences smoothly while preserving tense and clarity.", listOf("Object becomes subject", "Appropriate auxiliary verbs", "When passive voice fits best")),

        // Class 9
        StudyChapter("c9_m1", 9, "Mathematics", "Number Systems & Polynomials", "Work with rational/irrational numbers, laws of exponents, and algebraic identities.", listOf("Rationalizing denominators", "Zeroes of a polynomial", "Factorization identities")),
        StudyChapter("c9_m2", 9, "Mathematics", "Linear Equations in Two Variables", "Plot lines on the Cartesian plane and interpret solutions graphically.", listOf("Standard form ax + by + c = 0", "Finding intercept points", "Parallel lines intuition")),
        StudyChapter("c9_s1", 9, "Science", "Motion & Equations of Kinematics", "Analyze speed, velocity, acceleration, and distance-time / velocity-time graphs.", listOf("v = u + at", "s = ut + 1/2 at²", "v² - u² = 2as")),
        StudyChapter("c9_s2", 9, "Science", "Atoms, Molecules & Mole Basics", "Understand atomic mass, chemical formulas, and conservation of mass.", listOf("Writing ionic formulas", "Law of constant proportions", "Atomic number vs mass number")),
        StudyChapter("c9_ss1", 9, "Social Science", "Constitutional Design & Democracy", "Explore rights, duties, separation of powers, and democratic decision making.", listOf("Key preamble values", "Checks and balances", "Citizen participation")),
        StudyChapter("c9_e1", 9, "English", "Analytical Reading & Prose", "Break down tone, imagery, and character motivation in literary prose.", listOf("Quoting concise evidence", "Comparing perspectives", "Polished conclusion lines")),
        StudyChapter("c9_ca1", 9, "Computer Applications", "Foundations of Computing", "Overview of CPU architecture, memory hierarchy, OS basics, and digital safety.", listOf("Input-process-output cycle", "RAM vs secondary storage", "Safe password habits")),

        // Class 10
        StudyChapter("c10_m1", 10, "Mathematics", "Quadratic Equations", "Solve ax² + bx + c = 0 using factorization and the quadratic formula.", listOf("Discriminant D = b² - 4ac", "Nature of roots (D > 0, D = 0, D < 0)", "Word problem modeling")),
        StudyChapter("c10_m2", 10, "Mathematics", "Introduction to Trigonometry", "Master sin, cos, tan ratios, standard angles, and foundational identities.", listOf("SOH-CAH-TOA ratios", "Values at 0°, 30°, 45°, 60°, 90°", "sin²θ + cos²θ = 1")),
        StudyChapter("c10_m3", 10, "Mathematics", "Arithmetic Progressions", "Compute nth terms and partial sums for evenly spaced sequences.", listOf("aₙ = a + (n - 1)d", "Sₙ = n/2 [2a + (n - 1)d]", "Identifying common difference d")),
        StudyChapter("c10_s1", 10, "Science", "Electricity & Circuits", "Connect voltage, current, resistance, Ohm's law, and electric power.", listOf("V = I × R", "Series vs parallel resistance", "Power P = V × I = I²R")),
        StudyChapter("c10_s2", 10, "Science", "Chemical Reactions & Equations", "Balance equations and classify combination, decomposition, displacement, and redox reactions.", listOf("Atom counting method", "Exothermic vs endothermic", "Oxidation & reduction clues")),
        StudyChapter("c10_s3", 10, "Science", "Light: Reflection & Refraction", "Use mirror and lens formulas with sign conventions to trace real and virtual images.", listOf("1/f = 1/v + 1/u (mirrors)", "1/f = 1/v - 1/u (lenses)", "Refractive index n = c / v")),
        StudyChapter("c10_ss1", 10, "Social Science", "Development & Sectors of Economy", "Compare primary, secondary, and tertiary sectors and human development indicators.", listOf("GDP vs well-being metrics", "Organized vs unorganized sectors", "Sustainable development")),
        StudyChapter("c10_e1", 10, "English", "Formal Writing & Comprehension", "Draft crisp formal letters, analytical paragraphs, and error-free grammar edits.", listOf("Concise opening purpose", "Data-backed paragraph body", "Proofreading checklist")),
        StudyChapter("c10_ca1", 10, "Computer Applications", "HTML, CSS & Web Basics", "Structure semantic web pages, style cards with CSS, and practice safe browsing.", listOf("Headings, lists, links, images", "Box model spacing", "HTTPS and privacy basics")),

        // Class 11
        StudyChapter("c11_m1", 11, "Mathematics", "Sets, Relations & Functions", "Build rigorous notation for subsets, Venn diagrams, domain, and range.", listOf("Union, intersection, complement", "Mapping inputs to unique outputs", "Standard function graphs")),
        StudyChapter("c11_p1", 11, "Physics", "Laws of Motion & Vectors", "Resolve vectors and apply Newton's three laws to free-body diagrams.", listOf("Component resolution", "F_net = m × a", "Static vs kinetic friction")),
        StudyChapter("c11_c1", 11, "Chemistry", "Structure of Atom & Bonding", "Connect quantum numbers, orbital filling, and covalent/ionic bond shapes.", listOf("Aufbau & Pauli principles", "Lewis dot structures", "Electronegativity trends")),
        StudyChapter("c11_cs1", 11, "Computer Science", "Python Fundamentals & Logic", "Write clean loops, conditionals, functions, and trace boolean expressions.", listOf("Data types & mutability", "Input validation patterns", "Debugging step by step")),
        StudyChapter("c11_e1", 11, "English", "Note-Making & Summarizing", "Convert long informational texts into structured outlines and concise summaries.", listOf("Abbreviation keys", "Hierarchical bulleting", "Objective phrasing")),

        // Class 12
        StudyChapter("c12_m1", 12, "Mathematics", "Differential & Integral Calculus", "Master derivatives, chain rule, maxima/minima, and definite integrals.", listOf("Rate of change interpretation", "First & second derivative tests", "Fundamental theorem of calculus")),
        StudyChapter("c12_p1", 12, "Physics", "Electrostatics & Current", "Understand Coulomb's law, electric field/potential, capacitance, and Kirchhoff rules.", listOf("Flux & Gauss law intuition", "Capacitors in series/parallel", "Loop & junction equations")),
        StudyChapter("c12_c1", 12, "Chemistry", "Electrochemistry & Kinetics", "Explore galvanic cells, Nernst concepts, reaction rates, and activation energy.", listOf("Anode vs cathode flow", "First-order half-life", "Catalyst effect on Ea")),
        StudyChapter("c12_cs1", 12, "Computer Science", "Data Structures, SQL & Networks", "Practice stacks, queues, SELECT/JOIN SQL queries, and HTTP/TCP fundamentals.", listOf("LIFO vs FIFO operations", "Primary & foreign keys", "Client-server packet flow")),
        StudyChapter("c12_e1", 12, "English", "Critical Essays & Report Writing", "Craft balanced arguments, formal reports, and crisp textual analysis.", listOf("Clear thesis statement", "Evidence-linked transitions", "Actionable conclusions"))
    )

    val allQuizQuestions: List<StudyQuizQuestion> = listOf(
        StudyQuizQuestion(
            id = "q_math_quad",
            classLevel = 10,
            subject = "Mathematics",
            question = "For the quadratic equation 2x² - 4x + 2 = 0, what is the nature of its roots?",
            options = listOf("Two distinct real roots", "Two equal real roots", "No real roots", "One real and one imaginary root"),
            correctIndex = 1,
            hint = "Calculate the discriminant D = b² - 4ac first.",
            explanation = "Here a = 2, b = -4, c = 2. Discriminant D = (-4)² - 4(2)(2) = 16 - 16 = 0. When D = 0, the equation has two equal real roots (x = 1)."
        ),
        StudyQuizQuestion(
            id = "q_math_trig",
            classLevel = 10,
            subject = "Mathematics",
            question = "What is the exact value of sin²30° + cos²30°?",
            options = listOf("0.5", "0.75", "1", "1.5"),
            correctIndex = 2,
            hint = "Think of the fundamental Pythagorean trigonometric identity.",
            explanation = "For any angle θ, sin²θ + cos²θ = 1. Checking: (1/2)² + (√3/2)² = 1/4 + 3/4 = 1."
        ),
        StudyQuizQuestion(
            id = "q_math_ap",
            classLevel = 10,
            subject = "Mathematics",
            question = "What is the 6th term of the AP: 5, 9, 13, 17, ...?",
            options = listOf("21", "25", "29", "24"),
            correctIndex = 1,
            hint = "Use aₙ = a + (n - 1)d with common difference d = 4.",
            explanation = "With a = 5, d = 4, and n = 6: a₆ = 5 + (6 - 1) × 4 = 5 + 20 = 25."
        ),
        StudyQuizQuestion(
            id = "q_sci_ohm",
            classLevel = 10,
            subject = "Science",
            question = "A 12V battery drives a 2A current through a resistor. What is the resistance?",
            options = listOf("24 Ω", "6 Ω", "0.17 Ω", "10 Ω"),
            correctIndex = 1,
            hint = "Rearrange Ohm's law V = I × R to solve for R.",
            explanation = "Resistance R = V / I = 12 V / 2 A = 6 Ω."
        ),
        StudyQuizQuestion(
            id = "q_sci_parallel",
            classLevel = 10,
            subject = "Science",
            question = "Two 6 Ω resistors connected in parallel have an equivalent resistance of:",
            options = listOf("12 Ω", "6 Ω", "3 Ω", "1.5 Ω"),
            correctIndex = 2,
            hint = "In parallel, 1/R_eq = 1/R₁ + 1/R₂.",
            explanation = "1/R_eq = 1/6 + 1/6 = 2/6 = 1/3, so R_eq = 3 Ω. Parallel branches always reduce total resistance below the smallest branch."
        ),
        StudyQuizQuestion(
            id = "q_gen_cs",
            classLevel = 12,
            subject = "Computer Science",
            question = "Which data structure operates on Last-In, First-Out (LIFO) order?",
            options = listOf("Queue", "Stack", "Linked List", "Hash Map"),
            correctIndex = 1,
            hint = "Think of plates stacked vertically on a counter.",
            explanation = "A stack pops the most recently pushed element first (LIFO). Queues use FIFO (First-In, First-Out)."
        ),
        StudyQuizQuestion(
            id = "q_gen_phys",
            classLevel = 11,
            subject = "Physics",
            question = "If net force on a 4 kg object is 20 N, what is its acceleration?",
            options = listOf("80 m/s²", "5 m/s²", "16 m/s²", "0.2 m/s²"),
            correctIndex = 1,
            hint = "Apply Newton's second law: F = m × a.",
            explanation = "a = F / m = 20 N / 4 kg = 5 m/s²."
        ),
        StudyQuizQuestion(
            id = "q_gen_motion",
            classLevel = 9,
            subject = "Science",
            question = "A car starts from rest (u = 0) and accelerates at 2 m/s² for 5 s. Its final velocity is:",
            options = listOf("7 m/s", "10 m/s", "25 m/s", "2.5 m/s"),
            correctIndex = 1,
            hint = "Use the first equation of motion: v = u + at.",
            explanation = "v = 0 + (2 × 5) = 10 m/s."
        )
    )

    val allFlashcards: List<StudyFlashcard> = listOf(
        StudyFlashcard("f1", 10, "Mathematics", "Quadratic Formula", "x = (-b ± √(b² - 4ac)) / (2a)\nUsed when factoring ax² + bx + c = 0 is not immediate."),
        StudyFlashcard("f2", 10, "Mathematics", "Discriminant Rules", "D > 0: 2 distinct real roots\nD = 0: 2 equal real roots\nD < 0: No real roots"),
        StudyFlashcard("f3", 10, "Science", "Ohm's Law & Power", "V = I × R\nP = V × I = I²R = V²/R\nUnit of power: Watt (W)"),
        StudyFlashcard("f4", 10, "Science", "Mirror vs Lens Formula", "Mirror: 1/f = 1/v + 1/u\nLens: 1/f = 1/v - 1/u"),
        StudyFlashcard("f5", 10, "Mathematics", "sin²θ + cos²θ", "Always equals 1 for any real angle θ."),
        StudyFlashcard("f6", 12, "Computer Science", "Stack vs Queue", "Stack = LIFO (push / pop)\nQueue = FIFO (enqueue / dequeue)"),
        StudyFlashcard("f7", 11, "Physics", "Newton's Second Law", "F_net = m × a\nAcceleration is proportional to net force and inversely proportional to mass.")
    )

    fun chaptersFor(classLevel: Int, subject: String): List<StudyChapter> {
        val exact = allChapters.filter { it.classLevel == classLevel && it.subject == subject }
        return if (exact.isNotEmpty()) exact else allChapters.filter { it.classLevel == classLevel }
    }

    fun quizFor(classLevel: Int, subject: String): List<StudyQuizQuestion> {
        val bySubject = allQuizQuestions.filter { it.classLevel == classLevel && it.subject == subject }
        if (bySubject.isNotEmpty()) return bySubject
        val byClass = allQuizQuestions.filter { it.classLevel == classLevel }
        return if (byClass.isNotEmpty()) byClass else allQuizQuestions.take(5)
    }

    fun flashcardsFor(classLevel: Int, subject: String): List<StudyFlashcard> {
        val bySubject = allFlashcards.filter { it.classLevel == classLevel && it.subject == subject }
        if (bySubject.isNotEmpty()) return bySubject
        return allFlashcards
    }
}
