SELECT s.*, c.client_name, c.client_type, c.region, p.product_name, p.category, p.unit,
       d.manager_id, m.manager_name, s.revenue - s.cost AS gross_profit,
       date_trunc('month', s.shipment_date)::date AS shipment_month
FROM stroypartner.sales s
JOIN stroypartner.clients c USING (client_id)
JOIN stroypartner.products p USING (product_id)
JOIN stroypartner.deals d USING (deal_id)
JOIN stroypartner.managers m ON m.manager_id = d.manager_id;
