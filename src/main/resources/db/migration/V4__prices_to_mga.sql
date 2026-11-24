-- prices were USD; the store now sells in Ariary. One-time conversion at ~4603 Ar/USD (24 Nov 2026), rounded to 100 Ar.
update product set price = round(price * 4603.46 / 100) * 100;
