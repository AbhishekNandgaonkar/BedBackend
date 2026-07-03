-- Table structure for table `bedmast`
--

DROP TABLE IF EXISTS `bedmast`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bedmast` (
  `recno` int(11) NOT NULL AUTO_INCREMENT,
  `name` varchar(45) COLLATE utf8_unicode_ci DEFAULT NULL,
  `size` int(5) DEFAULT NULL,
  `croprecno` int(5) DEFAULT NULL,
  `varietyrecno` int(5) DEFAULT NULL,
  `plantationdate` int(8) DEFAULT NULL,
  `n` int(5) DEFAULT NULL,
  `p` int(5) DEFAULT NULL,
  `k` int(5) DEFAULT NULL,
  `ph` decimal(8,2) DEFAULT NULL,
  `plantdistance` int(5) DEFAULT NULL,
  `image` longblob,
  `details` varchar(200) COLLATE utf8_unicode_ci DEFAULT NULL,
  `seedsapling` varchar(45) COLLATE utf8_unicode_ci DEFAULT NULL,
  `tenant` varchar(10) COLLATE utf8_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`recno`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8 COLLATE=utf8_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bedmast`
--

LOCK TABLES `bedmast` WRITE;
/*!40000 ALTER TABLE `bedmast` DISABLE KEYS */;
/*!40000 ALTER TABLE `bedmast` ENABLE KEYS */;
UNLOCK TABLES;