SELECT DISTINCT d.deal_id, d.created_at, c.client_type, c.region, m.manager_name, h.stage,
       CASE h.stage WHEN 'Заявка' THEN 1 WHEN 'Коммерческое предложение' THEN 2
            WHEN 'Переговоры' THEN 3 WHEN 'Подтверждённый заказ' THEN 4 END AS stage_order
FROM stroypartner.deals d JOIN stroypartner.deal_stage_history h USING (deal_id)
JOIN stroypartner.clients c USING (client_id) JOIN stroypartner.managers m ON m.manager_id = d.manager_id;
