SELECT task.*, c.client_name, c.client_type, c.region, m.manager_name,
       t.transfer_date, t.implementation_phase, t.process_version
FROM stroypartner.contact_tasks task JOIN stroypartner.clients c USING (client_id)
JOIN stroypartner.managers m USING (manager_id)
LEFT JOIN stroypartner.client_transfers t ON t.transfer_id = task.transfer_id;
