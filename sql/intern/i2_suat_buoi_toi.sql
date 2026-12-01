-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title  ,r.name ,s.start_time ,s.available_seats
from Showtimes s 
join Rooms r on s.room_id = r.id 
join Movies m on s.movie_id = m.id
where  s.start_time between '18:00:00' and '23:59:59' and s.available_seats > 0 
order by s.available_seats asc, r.name asc;