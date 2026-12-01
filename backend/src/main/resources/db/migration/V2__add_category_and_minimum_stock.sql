ALTER TABLE public.products
    ADD COLUMN category VARCHAR(32) NOT NULL DEFAULT 'OTHER';

ALTER TABLE public.products
    ADD COLUMN minimum_stock INTEGER NOT NULL DEFAULT 0;

ALTER TABLE public.products
    ADD CONSTRAINT products_category_check CHECK (category IN (
        'AUTOMATION', 'SENSORS', 'ELECTRICAL_COMPONENTS', 'MECHANICAL_COMPONENTS', 'PNEUMATICS', 'OTHER'
    ));

ALTER TABLE public.products
    ADD CONSTRAINT products_minimum_stock_check CHECK (minimum_stock >= 0);
