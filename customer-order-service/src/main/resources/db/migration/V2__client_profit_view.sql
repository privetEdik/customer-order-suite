create or replace view client_profit as
select c.id as client_id,
       coalesce(sum(
                        case
                            when o.status = 'PROCESSED' and o.supplier_id = c.id then o.price
                            when o.status = 'PROCESSED' and o.consumer_id = c.id then -o.price
                            else 0
                            end
                ), 0) as profit
from clients c
         left join orders o on (o.supplier_id=c.id or o.consumer_id=c.id)
group by c.id;
