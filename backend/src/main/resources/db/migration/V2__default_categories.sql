-- Catalogo de categorias padrao, copiado para cada usuario no cadastro.
-- Icones seguem os nomes do lucide-react usado no frontend.

CREATE TABLE default_category (
    code        VARCHAR(40) PRIMARY KEY,
    parent_code VARCHAR(40) REFERENCES default_category (code),
    name        VARCHAR(60) NOT NULL,
    type        VARCHAR(10) NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
    color       VARCHAR(7)  NOT NULL,
    icon        VARCHAR(40) NOT NULL,
    sort_order  INTEGER     NOT NULL
);

INSERT INTO default_category (code, parent_code, name, type, color, icon, sort_order) VALUES
    ('food',               NULL,        'Alimentação',        'EXPENSE', '#E76F51', 'utensils',        10),
    ('food.groceries',     'food',      'Supermercado',       'EXPENSE', '#E76F51', 'shopping-cart',   11),
    ('food.restaurants',   'food',      'Restaurantes',       'EXPENSE', '#E76F51', 'utensils-crossed',12),
    ('food.delivery',      'food',      'Delivery',           'EXPENSE', '#E76F51', 'bike',            13),
    ('transport',          NULL,        'Transporte',         'EXPENSE', '#2A9D8F', 'car',             20),
    ('transport.fuel',     'transport', 'Combustível',        'EXPENSE', '#2A9D8F', 'fuel',            21),
    ('transport.ride',     'transport', 'App de transporte',  'EXPENSE', '#2A9D8F', 'car-taxi-front',  22),
    ('transport.parking',  'transport', 'Estacionamento',     'EXPENSE', '#2A9D8F', 'square-parking',  23),
    ('housing',            NULL,        'Moradia',            'EXPENSE', '#8D6E63', 'house',           30),
    ('health',             NULL,        'Saúde',              'EXPENSE', '#D62828', 'heart-pulse',     40),
    ('leisure',            NULL,        'Lazer',              'EXPENSE', '#9B5DE5', 'party-popper',    50),
    ('education',          NULL,        'Educação',           'EXPENSE', '#3A86FF', 'graduation-cap',  60),
    ('subscriptions',      NULL,        'Assinaturas',        'EXPENSE', '#F15BB5', 'repeat',          70),
    ('shopping',           NULL,        'Compras',            'EXPENSE', '#F4A261', 'shopping-bag',    80),
    ('taxes',              NULL,        'Impostos e Taxas',   'EXPENSE', '#6C757D', 'landmark',        90),
    ('other_expense',      NULL,        'Outros',             'EXPENSE', '#94A3B8', 'circle-ellipsis', 99),
    ('salary',             NULL,        'Salário',            'INCOME',  '#2E7D32', 'wallet',         110),
    ('investments',        NULL,        'Investimentos',      'INCOME',  '#1B998B', 'trending-up',    120),
    ('refunds',            NULL,        'Reembolsos',         'INCOME',  '#43AA8B', 'undo-2',         130),
    ('other_income',       NULL,        'Outras receitas',    'INCOME',  '#90BE6D', 'circle-plus',    199);
