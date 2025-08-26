-- Клиенты
create table clients (
                         id uuid primary key,
                         name varchar(255) not null,
                         email varchar(255) not null unique,
                         address varchar(500),
                         active boolean not null default true,
                         deactivated_at timestamptz,
                         created_at   timestamptz not null default now()
);

-- Заказы (status храним как текст + check)
create table orders (
                        id uuid primary key,
                        title varchar(255) not null,
                        supplier_id uuid not null references clients(id),
                        consumer_id uuid not null references clients(id),
                        price numeric(19,2) not null check (price > 0),
                        started_at timestamptz not null,
                        finished_at timestamptz,
                        created_at  timestamptz not null default now(),
                        status varchar(16) not null,
                        constraint uk_order_business_key unique (title, supplier_id, consumer_id),
                        constraint chk_supplier_not_consumer check (supplier_id <> consumer_id),
                        constraint chk_status check (status in ('PENDING','PROCESSED','REJECTED'))
);

-- оставить одиночные (для OR по supplier/consumer и BitmapOr планов)
create index if not exists idx_orders_supplier on orders(supplier_id);
create index if not exists idx_orders_consumer on orders(consumer_id);

-- добавить частичный под «pending по consumer» (самый точный и лёгкий)
create index if not exists idx_orders_pending_consumer
    on orders(consumer_id)
    where status='PENDING';

