-- I3. Vé đã xác nhận của khách GOLD (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select b.id ,c.full_name ,m.title ,b.total_amount
from Booking b
join Customers c on b.customer_id = c.id
join Showtimes s on b.showtime_id = s.id
join Movies m on s.movie_id = m.id
where b.status = 'CONFIRMED' and c.member_level = 'GOLD'
order by b.total_amount desc , b.id asc ;