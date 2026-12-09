package ru.stroypartner.generator.catalog

/** Fictional names derived from stable order without consuming the behaviour RNG. */
internal object PersonNames {
    private val surnames =
        listOf(
            "Иванов" to "Иванова",
            "Смирнов" to "Смирнова",
            "Кузнецов" to "Кузнецова",
            "Попов" to "Попова",
            "Соколов" to "Соколова",
            "Лебедев" to "Лебедева",
            "Козлов" to "Козлова",
            "Новиков" to "Новикова",
            "Морозов" to "Морозова",
            "Петров" to "Петрова",
            "Волков" to "Волкова",
            "Орлов" to "Орлова",
            "Васильев" to "Васильева",
            "Зайцев" to "Зайцева",
            "Павлов" to "Павлова",
            "Семёнов" to "Семёнова",
            "Голубев" to "Голубева",
            "Виноградов" to "Виноградова",
            "Богданов" to "Богданова",
            "Воробьёв" to "Воробьёва",
            "Фёдоров" to "Фёдорова",
            "Михайлов" to "Михайлова",
            "Беляев" to "Беляева",
            "Тарасов" to "Тарасова",
            "Белов" to "Белова",
            "Комаров" to "Комарова",
            "Киселёв" to "Киселёва",
            "Макаров" to "Макарова",
            "Андреев" to "Андреева",
        )

    private val givenNames =
        listOf(
            "Александр Сергеевич" to "Анна Дмитриевна",
            "Дмитрий Андреевич" to "Елена Сергеевна",
            "Сергей Викторович" to "Ольга Андреевна",
            "Андрей Михайлович" to "Наталья Викторовна",
            "Михаил Алексеевич" to "Татьяна Алексеевна",
            "Алексей Дмитриевич" to "Мария Михайловна",
            "Иван Павлович" to "Ирина Павловна",
            "Павел Николаевич" to "Екатерина Олеговна",
            "Николай Игоревич" to "Светлана Игоревна",
            "Виктор Олегович" to "Юлия Николаевна",
            "Роман Евгеньевич" to "Анастасия Евгеньевна",
        )

    fun fullName(index: Int): String {
        val ordinal = index / 2
        val surname = surnames[index % surnames.size]
        val givenName = givenNames[ordinal % givenNames.size]
        return if (index % 2 == 0) "${surname.first} ${givenName.first}" else "${surname.second} ${givenName.second}"
    }
}
