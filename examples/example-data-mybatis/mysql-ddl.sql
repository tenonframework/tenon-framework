CREATE TABLE `products` (
    `id` bigint NOT NULL,
    `name` varchar(100) NOT NULL,
    `category` varchar(50) DEFAULT NULL,
    `price` decimal(10,2) NOT NULL,
    `stock` int NOT NULL DEFAULT '0',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB ;
