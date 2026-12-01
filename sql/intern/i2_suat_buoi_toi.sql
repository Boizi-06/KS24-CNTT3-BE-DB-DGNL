-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title  ,r.name ,s.start_time ,s.available_seats
from Movies m 
join Rooms r on m.room_id = r.id 
join Showtimes s on r.id = s.room_id
where  s.start_time between '18:00:00' and '23:59:59' and s.available_seats > 0 
order by s.start_time asc, r.name asc, m.title asc;