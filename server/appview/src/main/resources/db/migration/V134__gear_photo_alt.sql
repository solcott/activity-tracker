-- A gear item's photo description (feed/photo-descriptions), served beside its photo to whoever may see the item.
ALTER TABLE gear_items ADD COLUMN photo_alt VARCHAR(3000);
