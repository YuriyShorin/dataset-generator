--liquibase formatted sql
--changeset team3:002-tables dbms:postgresql
CREATE SEQUENCE stroypartner.clients_client_id_seq AS BIGINT;
CREATE TABLE stroypartner.clients (
    client_id BIGINT DEFAULT nextval('stroypartner.clients_client_id_seq'::regclass) PRIMARY KEY,
    client_name TEXT NOT NULL CHECK (btrim(client_name) <> ''),
    client_type VARCHAR(32) NOT NULL CHECK (client_type IN ('Федеральная сеть', 'Региональная сеть', 'Магазин', 'Дилер')),
    sales_channel VARCHAR(32) NOT NULL CHECK (sales_channel IN ('Прямые продажи', 'Дилерский канал')),
    region TEXT NOT NULL CHECK (btrim(region) <> ''),
    start_date DATE NOT NULL
);
ALTER SEQUENCE stroypartner.clients_client_id_seq OWNED BY stroypartner.clients.client_id;
CREATE SEQUENCE stroypartner.managers_manager_id_seq AS BIGINT;
CREATE TABLE stroypartner.managers (
    manager_id BIGINT DEFAULT nextval('stroypartner.managers_manager_id_seq'::regclass) PRIMARY KEY,
    manager_name TEXT NOT NULL CHECK (btrim(manager_name) <> ''),
    sales_group TEXT NOT NULL CHECK (btrim(sales_group) <> ''),
    hire_date DATE NOT NULL,
    termination_date DATE,
    CHECK (termination_date >= hire_date)
);
ALTER SEQUENCE stroypartner.managers_manager_id_seq OWNED BY stroypartner.managers.manager_id;
CREATE SEQUENCE stroypartner.client_assignments_assignment_id_seq AS BIGINT;
CREATE TABLE stroypartner.client_assignments (
    assignment_id BIGINT DEFAULT nextval('stroypartner.client_assignments_assignment_id_seq'::regclass) PRIMARY KEY,
    client_id BIGINT NOT NULL,
    manager_id BIGINT NOT NULL,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ,
    CHECK (valid_to > valid_from),
    CONSTRAINT client_assignments_no_overlap EXCLUDE USING gist
        (client_id stroypartner.gist_int8_ops WITH =, tstzrange(valid_from, valid_to, '[)') WITH &&)
);
ALTER SEQUENCE stroypartner.client_assignments_assignment_id_seq OWNED BY stroypartner.client_assignments.assignment_id;
CREATE SEQUENCE stroypartner.client_transfers_transfer_id_seq AS BIGINT;
CREATE TABLE stroypartner.client_transfers (
    transfer_id BIGINT DEFAULT nextval('stroypartner.client_transfers_transfer_id_seq'::regclass) PRIMARY KEY,
    client_id BIGINT NOT NULL,
    old_manager_id BIGINT NOT NULL,
    new_manager_id BIGINT NOT NULL,
    transfer_date TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    transfer_reason VARCHAR(32) NOT NULL CHECK (transfer_reason IN ('Увольнение', 'Отпуск', 'Внутренний перевод', 'Перераспределение')),
    transfer_status VARCHAR(32) NOT NULL CHECK (transfer_status IN ('Подготовка', 'Передан', 'Принят')),
    process_version VARCHAR(8) NOT NULL CHECK (process_version IN ('AS_IS', 'TO_BE')),
    history_complete BOOLEAN,
    terms_complete BOOLEAN,
    orders_checked BOOLEAN,
    next_action_set BOOLEAN,
    expected_purchase_date DATE,
    implementation_project_id BIGINT NOT NULL,
    implementation_phase VARCHAR(16) NOT NULL CHECK (implementation_phase IN ('AS_IS', 'IMPLEMENTATION', 'TO_BE')),
    adoption_probability NUMERIC(9,6) NOT NULL CHECK (adoption_probability BETWEEN 0 AND 1),
    CHECK (implementation_phase <> 'AS_IS' OR (process_version = 'AS_IS' AND adoption_probability = 0)),
    CHECK (implementation_phase <> 'TO_BE' OR (process_version = 'TO_BE' AND adoption_probability = 1)),
    UNIQUE (transfer_id, client_id),
    CHECK (old_manager_id <> new_manager_id),
    CHECK (accepted_at >= transfer_date),
    CHECK ((transfer_status = 'Принят') = (accepted_at IS NOT NULL)),
    CHECK (transfer_status = 'Подготовка' OR
        (history_complete IS NOT NULL AND terms_complete IS NOT NULL
         AND orders_checked IS NOT NULL AND next_action_set IS NOT NULL))
);
ALTER SEQUENCE stroypartner.client_transfers_transfer_id_seq OWNED BY stroypartner.client_transfers.transfer_id;
CREATE SEQUENCE stroypartner.contact_tasks_task_id_seq AS BIGINT;
CREATE TABLE stroypartner.contact_tasks (
    task_id BIGINT DEFAULT nextval('stroypartner.contact_tasks_task_id_seq'::regclass) PRIMARY KEY,
    transfer_id BIGINT,
    client_id BIGINT NOT NULL,
    manager_id BIGINT NOT NULL,
    task_type VARCHAR(32) NOT NULL CHECK (task_type IN ('Первичный контакт', 'Повторный контакт')),
    created_at TIMESTAMPTZ NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    contact_at TIMESTAMPTZ,
    status VARCHAR(32) NOT NULL CHECK (status IN ('Открыта', 'Выполнена', 'Отменена')),
    result TEXT,
    CHECK (due_at >= created_at),
    CHECK (completed_at >= created_at),
    CHECK (contact_at >= created_at),
    CHECK ((status = 'Выполнена') = (completed_at IS NOT NULL)),
    CHECK (contact_at IS NULL OR (status = 'Выполнена' AND contact_at <= completed_at))
);
ALTER SEQUENCE stroypartner.contact_tasks_task_id_seq OWNED BY stroypartner.contact_tasks.task_id;
CREATE SEQUENCE stroypartner.deals_deal_id_seq AS BIGINT;
CREATE TABLE stroypartner.deals (
    deal_id BIGINT DEFAULT nextval('stroypartner.deals_deal_id_seq'::regclass) PRIMARY KEY,
    client_id BIGINT NOT NULL,
    manager_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    planned_amount NUMERIC(18,2) NOT NULL CHECK (planned_amount >= 0),
    current_stage VARCHAR(64) NOT NULL CHECK (current_stage IN ('Заявка', 'Коммерческое предложение', 'Переговоры', 'Подтверждённый заказ')),
    status VARCHAR(32) NOT NULL CHECK (status IN ('Открыта', 'Успешно завершена', 'Проиграна')),
    closed_at TIMESTAMPTZ,
    loss_reason TEXT,
    UNIQUE (deal_id, client_id),
    CHECK (closed_at >= created_at),
    CHECK ((status = 'Открыта') = (closed_at IS NULL)),
    CHECK (loss_reason IS NULL OR status = 'Проиграна')
);
ALTER SEQUENCE stroypartner.deals_deal_id_seq OWNED BY stroypartner.deals.deal_id;
CREATE SEQUENCE stroypartner.deal_stage_history_stage_event_id_seq AS BIGINT;
CREATE TABLE stroypartner.deal_stage_history (
    stage_event_id BIGINT DEFAULT nextval('stroypartner.deal_stage_history_stage_event_id_seq'::regclass) PRIMARY KEY,
    deal_id BIGINT NOT NULL,
    stage VARCHAR(64) NOT NULL CHECK (stage IN ('Заявка', 'Коммерческое предложение', 'Переговоры', 'Подтверждённый заказ')),
    entered_at TIMESTAMPTZ NOT NULL,
    exited_at TIMESTAMPTZ,
    manager_id BIGINT NOT NULL,
    CHECK (exited_at > entered_at),
    CONSTRAINT deal_stage_history_no_overlap EXCLUDE USING gist
        (deal_id stroypartner.gist_int8_ops WITH =, tstzrange(entered_at, exited_at, '[)') WITH &&)
);
ALTER SEQUENCE stroypartner.deal_stage_history_stage_event_id_seq OWNED BY stroypartner.deal_stage_history.stage_event_id;
CREATE SEQUENCE stroypartner.products_product_id_seq AS BIGINT;
CREATE TABLE stroypartner.products (
    product_id BIGINT DEFAULT nextval('stroypartner.products_product_id_seq'::regclass) PRIMARY KEY,
    product_name TEXT NOT NULL CHECK (btrim(product_name) <> ''),
    category VARCHAR(32) NOT NULL CHECK (category IN (
        'Плиточный клей', 'Штукатурка', 'Шпаклёвка', 'Наливной пол', 'Стяжка пола',
        'Кладочная смесь', 'Затирка для швов', 'Гидроизоляция', 'Ремонтная смесь', 'Пескобетон'
    )),
    unit VARCHAR(24) NOT NULL CHECK (unit IN ('Мешок', 'Пакет', 'Ведро', 'Коробка'))
);
ALTER SEQUENCE stroypartner.products_product_id_seq OWNED BY stroypartner.products.product_id;
CREATE SEQUENCE stroypartner.sales_sale_line_id_seq AS BIGINT;
CREATE TABLE stroypartner.sales (
    sale_line_id BIGINT DEFAULT nextval('stroypartner.sales_sale_line_id_seq'::regclass) PRIMARY KEY,
    shipment_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    deal_id BIGINT NOT NULL,
    client_id BIGINT NOT NULL,
    order_date DATE NOT NULL,
    shipment_date DATE NOT NULL,
    product_id BIGINT NOT NULL,
    quantity NUMERIC(18,3) NOT NULL CHECK (quantity > 0 AND quantity <> 'NaN'::numeric),
    unit_price_before_discount NUMERIC(18,2) NOT NULL CHECK (unit_price_before_discount >= 0 AND unit_price_before_discount <> 'NaN'::numeric),
    discount_amount NUMERIC(18,2) NOT NULL CHECK (discount_amount >= 0 AND discount_amount <> 'NaN'::numeric),
    revenue NUMERIC(18,2) NOT NULL CHECK (revenue >= 0 AND revenue <> 'NaN'::numeric),
    cost NUMERIC(18,2) NOT NULL CHECK (cost >= 0 AND cost <> 'NaN'::numeric),
    CONSTRAINT sales_discount_within_gross CHECK (discount_amount <= ROUND(quantity * unit_price_before_discount, 2)),
    CONSTRAINT sales_revenue_matches_discount CHECK (revenue = ROUND(quantity * unit_price_before_discount, 2) - discount_amount),
    CHECK (shipment_date >= order_date)
);
ALTER SEQUENCE stroypartner.sales_sale_line_id_seq OWNED BY stroypartner.sales.sale_line_id;
CREATE TABLE stroypartner.client_abc_history (
    client_id BIGINT NOT NULL,
    calculation_date DATE NOT NULL,
    revenue_12m NUMERIC(18,2) NOT NULL CHECK (revenue_12m >= 0),
    abc_class VARCHAR(1) NOT NULL CHECK (abc_class IN ('A', 'B', 'C', 'N')),
    PRIMARY KEY (client_id, calculation_date)
);
CREATE TABLE stroypartner.client_crm_abc_history (
    client_id BIGINT NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    abc_class VARCHAR(1) NOT NULL CHECK (abc_class IN ('A', 'B', 'C', 'N')),
    PRIMARY KEY (client_id, recorded_at)
);
CREATE TABLE stroypartner.calendar (
    date DATE PRIMARY KEY,
    year SMALLINT NOT NULL,
    month SMALLINT NOT NULL CHECK (month BETWEEN 1 AND 12),
    is_workday BOOLEAN NOT NULL,
    CHECK (year = EXTRACT(YEAR FROM date)),
    CHECK (month = EXTRACT(MONTH FROM date))
);

CREATE SEQUENCE stroypartner.implementation_projects_project_id_seq AS BIGINT;
CREATE TABLE stroypartner.implementation_projects (
    project_id BIGINT DEFAULT nextval('stroypartner.implementation_projects_project_id_seq'::regclass) PRIMARY KEY,
    project_name TEXT NOT NULL CHECK (btrim(project_name) <> ''),
    planned_start DATE NOT NULL,
    planned_end DATE NOT NULL CHECK (planned_end >= planned_start),
    actual_start DATE,
    actual_end DATE,
    pilot_region TEXT NOT NULL CHECK (btrim(pilot_region) <> ''),
    CHECK (actual_end IS NULL OR (actual_start IS NOT NULL AND actual_end >= actual_start))
);
ALTER SEQUENCE stroypartner.implementation_projects_project_id_seq OWNED BY stroypartner.implementation_projects.project_id;
CREATE SEQUENCE stroypartner.implementation_work_packages_package_id_seq AS BIGINT;
CREATE TABLE stroypartner.implementation_work_packages (
    package_id BIGINT DEFAULT nextval('stroypartner.implementation_work_packages_package_id_seq'::regclass) PRIMARY KEY,
    project_id BIGINT NOT NULL,
    sequence_no INTEGER NOT NULL CHECK (sequence_no > 0),
    package_name TEXT NOT NULL CHECK (btrim(package_name) <> ''),
    acceptance_criterion TEXT NOT NULL CHECK (btrim(acceptance_criterion) <> ''),
    planned_start DATE NOT NULL,
    planned_end DATE NOT NULL CHECK (planned_end >= planned_start),
    actual_start DATE,
    actual_end DATE,
    budget NUMERIC(18,2) NOT NULL CHECK (budget > 0 AND budget < 'NaN'::numeric),
    UNIQUE (project_id, sequence_no),
    CHECK (actual_end IS NULL OR (actual_start IS NOT NULL AND actual_end >= actual_start))
);
ALTER SEQUENCE stroypartner.implementation_work_packages_package_id_seq OWNED BY stroypartner.implementation_work_packages.package_id;
CREATE SEQUENCE stroypartner.implementation_progress_progress_id_seq AS BIGINT;
CREATE TABLE stroypartner.implementation_progress (
    progress_id BIGINT DEFAULT nextval('stroypartner.implementation_progress_progress_id_seq'::regclass) PRIMARY KEY,
    package_id BIGINT NOT NULL,
    report_date DATE NOT NULL,
    planned_fraction NUMERIC(9,6) NOT NULL CHECK (planned_fraction BETWEEN 0 AND 1),
    completed_fraction NUMERIC(9,6) NOT NULL CHECK (completed_fraction BETWEEN 0 AND 1),
    actual_cost NUMERIC(18,2) NOT NULL CHECK (actual_cost >= 0 AND actual_cost < 'NaN'::numeric),
    UNIQUE (package_id, report_date)
);
ALTER SEQUENCE stroypartner.implementation_progress_progress_id_seq OWNED BY stroypartner.implementation_progress.progress_id;
COMMENT ON TABLE stroypartner.implementation_projects IS 'Один проект внедрения. Даты плана — исходный baseline; фактические даты — только наступившие к срезу события.';
COMMENT ON COLUMN stroypartner.implementation_projects.pilot_region IS 'Первый регион пилота. Остальные регионы подключаются при масштабировании.';
COMMENT ON TABLE stroypartner.implementation_work_packages IS 'Один этап плана внедрения с неизменным бюджетом и критерием приёмки; бюджет проекта BAC = SUM(budget).';
COMMENT ON COLUMN stroypartner.implementation_work_packages.budget IS 'Бюджет этапа в рублях. EV = ROUND(budget * completed_fraction, 2); PV = ROUND(budget * planned_fraction, 2).';
COMMENT ON COLUMN stroypartner.implementation_work_packages.actual_start IS 'NULL — этап ещё не начался к дате среза.';
COMMENT ON COLUMN stroypartner.implementation_work_packages.actual_end IS 'NULL — этап ещё не принят полностью к дате среза.';
COMMENT ON TABLE stroypartner.implementation_progress IS 'Один накопительный снимок этапа на отчётную дату (конец дня). Снимки разных дат не суммировать. Все этапы имеют общие даты отчётности.';
COMMENT ON COLUMN stroypartner.implementation_progress.planned_fraction IS 'Накопительная плановая доля работ от 0 до 1 по исходному baseline, не процент расходов.';
COMMENT ON COLUMN stroypartner.implementation_progress.completed_fraction IS 'Накопительная доля принятых результатов от 0 до 1. Синтетическая оценка физического прогресса, независимо от затрат.';
COMMENT ON COLUMN stroypartner.implementation_progress.actual_cost IS 'AC: накопительные фактические затраты на этап к концу отчётной даты, рубли; перерасход допустим.';
COMMENT ON COLUMN stroypartner.client_transfers.implementation_project_id IS 'Проект внедрения, относительно которого определена стадия передачи.';
COMMENT ON COLUMN stroypartner.client_transfers.implementation_phase IS 'Календарная стадия: AS_IS до внедрения, IMPLEMENTATION во время, TO_BE после фактического завершения. Не версия применённого регламента.';
COMMENT ON COLUMN stroypartner.client_transfers.adoption_probability IS 'Модельная вероятность применения нового регламента в регионе на дату передачи, от 0 до 1; не доля выполненных работ и не EV.';
COMMENT ON COLUMN stroypartner.client_transfers.process_version IS 'Фактически применённый регламент AS_IS или TO_BE. В период IMPLEMENTATION допустимы оба.';
COMMENT ON TABLE stroypartner.clients IS 'Одна строка — один B2B-клиент; тип и канал продаж независимы.';
COMMENT ON COLUMN stroypartner.clients.client_name IS 'Вымышленное наименование ИП с ФИО или фирмы; не уникальный идентификатор, ключ клиента — client_id.';
COMMENT ON COLUMN stroypartner.clients.client_name IS 'Вымышленное наименование клиента: ИП с ФИО или название юридического лица. Не идентификатор; совпадение названий допустимо.';
COMMENT ON TABLE stroypartner.managers IS 'Одна строка — один менеджер.';
COMMENT ON COLUMN stroypartner.managers.termination_date IS 'NULL — дата увольнения не задана.';
COMMENT ON TABLE stroypartner.client_assignments IS 'Период ответственности, включая исходное закрепление до первой передачи. Интервал [valid_from, valid_to), NULL valid_to — без верхней границы.';
COMMENT ON TABLE stroypartner.client_transfers IS 'Одна передача одного клиента. Прежний менеджер может быть недоступен; его участие не требуется.';
COMMENT ON COLUMN stroypartner.client_transfers.history_complete IS 'Исторический снимок при передаче, не обновлять при исправлении карточки. false — неполнота; NULL — снимок ещё не сделан в состоянии «Подготовка».';
COMMENT ON COLUMN stroypartner.client_transfers.terms_complete IS 'Исторический снимок условий: false — неполнота; NULL допустим до снимка в состоянии «Подготовка».';
COMMENT ON COLUMN stroypartner.client_transfers.orders_checked IS 'Исторический снимок проверки заказов: false — не проверены; NULL допустим до снимка в состоянии «Подготовка».';
COMMENT ON COLUMN stroypartner.client_transfers.next_action_set IS 'Исторический снимок следующего действия: false — не задано; NULL допустим до снимка в состоянии «Подготовка».';
COMMENT ON COLUMN stroypartner.client_transfers.accepted_at IS 'NULL — приём ещё не подтверждён.';
COMMENT ON COLUMN stroypartner.client_transfers.expected_purchase_date IS 'Ожидание на момент передачи; NULL — дата неизвестна.';
COMMENT ON TABLE stroypartner.contact_tasks IS 'Одна задача на контакт. Просрочка вычисляется по due_at и состоянию, отдельного флага нет.';
COMMENT ON COLUMN stroypartner.contact_tasks.transfer_id IS 'NULL — обычная задача без привязки к передаче.';
COMMENT ON COLUMN stroypartner.contact_tasks.completed_at IS 'Время выполнения задачи; NULL для открытых и отменённых задач. Попытка может завершиться без разговора.';
COMMENT ON COLUMN stroypartner.contact_tasks.contact_at IS 'Время состоявшегося разговора; NULL — контакта не было, в том числе при выполненной попытке.';
COMMENT ON COLUMN stroypartner.contact_tasks.result IS 'NULL — текстовый результат не записан.';
COMMENT ON TABLE stroypartner.deals IS 'Возможность продажи, включая проигранные и сделки без продаж. Ответственный за сделку может отличаться от ответственного за клиента.';
COMMENT ON COLUMN stroypartner.deals.planned_amount IS 'Плановая сумма в рублях.';
COMMENT ON COLUMN stroypartner.deals.closed_at IS 'NULL — сделка открыта.';
COMMENT ON COLUMN stroypartner.deals.loss_reason IS 'Необязательная причина проигрыша; NULL — не записана или сделка не проиграна.';
COMMENT ON TABLE stroypartner.deal_stage_history IS 'Одно пребывание на этапе, повторный вход — новая строка. Интервал [entered_at, exited_at); NULL — этап не закрыт.';
COMMENT ON COLUMN stroypartner.deal_stage_history.manager_id IS 'Ответственный при входе на этап, не текущий менеджер клиента.';
COMMENT ON TABLE stroypartner.products IS 'Одна строка — один SKU.';
COMMENT ON COLUMN stroypartner.products.category IS 'Категория сухой строительной смеси на русском языке, с заглавной буквы.';
COMMENT ON COLUMN stroypartner.products.unit IS 'Вид упаковки: Мешок, Пакет, Ведро или Коробка. Количество и цена относятся к одной упаковке; её масса указана в названии SKU.';
COMMENT ON TABLE stroypartner.sales IS 'Одна товарная позиция состоявшейся отгрузки. Без отмен и возвратов. Прибыль = revenue - cost, может быть отрицательной.';
COMMENT ON COLUMN stroypartner.sales.order_id IS 'Группировочный идентификатор заказа без FK. Один заказ может отгружаться частями.';
COMMENT ON COLUMN stroypartner.sales.shipment_id IS 'Группировочный идентификатор отгрузки без FK.';
COMMENT ON COLUMN stroypartner.sales.quantity IS 'Количество в единицах products.unit.';
COMMENT ON COLUMN stroypartner.sales.unit_price_before_discount IS 'Цена единицы до скидки, рубли без НДС. Сумма строки до скидки = ROUND(quantity * unit_price_before_discount, 2).';
COMMENT ON COLUMN stroypartner.sales.discount_amount IS 'Общая скидка на всю товарную строку, рубли без НДС; 0 — скидки нет. revenue = ROUND(quantity * unit_price_before_discount, 2) - discount_amount.';
COMMENT ON COLUMN stroypartner.sales.revenue IS 'Рубли после скидок, без НДС.';
COMMENT ON COLUMN stroypartner.sales.cost IS 'Себестоимость строки в рублях.';
COMMENT ON TABLE stroypartner.client_abc_history IS 'Расчётный ABC-класс клиента по продажам за предыдущие 12 месяцев, независимо от записанного CRM-класса. Для передачи берётся последний расчёт строго до неё.';
COMMENT ON TABLE stroypartner.client_crm_abc_history IS 'История записанного в CRM ABC-класса клиента, независимо от расчётного client_abc_history; расхождение допустимо. На дату анализа используется последняя запись не позже этой даты.';
COMMENT ON COLUMN stroypartner.client_crm_abc_history.recorded_at IS 'Момент записи класса в CRM; не дата расчёта класса по продажам.';
COMMENT ON COLUMN stroypartner.client_crm_abc_history.abc_class IS 'Записанный CRM-класс A, B, C или N; может устареть и отличаться от расчётного класса.';
COMMENT ON COLUMN stroypartner.client_abc_history.revenue_12m IS 'Выручка за предыдущие 12 месяцев, рубли.';
COMMENT ON COLUMN stroypartner.client_abc_history.abc_class IS 'A — примерно первые 80% выручки, B — следующие 15%, C — остаток, N — нет истории продаж. Границы расчёта предстоит согласовать.';
COMMENT ON TABLE stroypartner.calendar IS 'Одна календарная дата. Производственный календарь для SLA и сезонности, не заменять правилом понедельник–пятница. Записи не создаются миграцией.';
--rollback DROP TABLE stroypartner.calendar;
--rollback DROP TABLE stroypartner.implementation_progress;
--rollback DROP TABLE stroypartner.implementation_work_packages;
--rollback DROP TABLE stroypartner.implementation_projects;
--rollback DROP TABLE stroypartner.client_crm_abc_history;
--rollback DROP TABLE stroypartner.client_abc_history;
--rollback DROP TABLE stroypartner.sales;
--rollback DROP TABLE stroypartner.products;
--rollback DROP TABLE stroypartner.deal_stage_history;
--rollback DROP TABLE stroypartner.deals;
--rollback DROP TABLE stroypartner.contact_tasks;
--rollback DROP TABLE stroypartner.client_transfers;
--rollback DROP TABLE stroypartner.client_assignments;
--rollback DROP TABLE stroypartner.managers;
--rollback DROP TABLE stroypartner.clients;
