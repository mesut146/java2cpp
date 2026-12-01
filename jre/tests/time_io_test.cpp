#include "jre_check.h"

#include "jre/java/io/File.h"
#include "jre/java/io/PrintStream.h"
#include "jre/java/lang/System.h"
#include "jre/java/nio/file/Path.h"
#include "jre/java/nio/file/Paths.h"
#include "jre/java/time/Duration.h"
#include "jre/java/time/Instant.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/time/LocalTime.h"

#include <filesystem>
#include <sstream>
#include <string>
#include <vector>

using jre_test::s;

void time_io_tests() {
    java::time::LocalDate* date = java::time::LocalDate::of(2024, 2, 29);
    JRE_CHECK(date->isLeapYear());
    JRE_CHECK(date->getYear() == 2024);
    JRE_CHECK(date->getMonthValue() == 2);
    JRE_CHECK(date->getDayOfMonth() == 29);
    JRE_CHECK_TEXT(date->toString(), "2024-02-29");
    java::time::LocalDate* next = date->plusDays(1);
    JRE_CHECK(next->getMonthValue() == 3);
    JRE_CHECK(next->getDayOfMonth() == 1);
    JRE_CHECK(!java::time::LocalDate::of(2023, 1, 1)->isLeapYear());

    java::time::LocalTime* time = java::time::LocalTime::of(23, 59, 58);
    JRE_CHECK(time->getHour() == 23);
    JRE_CHECK(time->getMinute() == 59);
    JRE_CHECK(time->getSecond() == 58);
    JRE_CHECK(time->plusSeconds(1)->getSecond() == 59);

    java::time::Duration* duration = java::time::Duration::ofSeconds(90);
    JRE_CHECK(duration->toMillis() == 90000);
    JRE_CHECK(duration->toMinutes() == 1);
    JRE_CHECK(duration->getSeconds() == 90);
    JRE_CHECK(java::time::Duration::ofMillis(1500)->getNano() == 500000000);
    JRE_CHECK(duration->plusSeconds(30)->getSeconds() == 120);
    JRE_CHECK(!duration->isZero());

    java::time::Instant* instant = java::time::Instant::ofEpochMilli(1000);
    JRE_CHECK(instant->getEpochSecond() == 1);
    JRE_CHECK(instant->plusSeconds(2)->getEpochSecond() == 3);
    JRE_CHECK(instant->isBefore(instant->plusSeconds(1)));
    JRE_CHECK(instant->toEpochMilli() == 1000);

    //file creation/metadata in a scratch directory
    std::filesystem::path dir =
            std::filesystem::temp_directory_path() / "j2cpp-jre-standalone-tests";
    std::filesystem::create_directories(dir);
    std::string target = (dir / "sample.txt").string();
    std::filesystem::remove(target);
    java::io::File* file = new java::io::File(s(target.c_str()));
    JRE_CHECK(!file->exists());
    JRE_CHECK(file->createNewFile());
    JRE_CHECK(file->exists());
    JRE_CHECK(file->isFile());
    JRE_CHECK_TEXT(file->getName(), "sample.txt");
    JRE_CHECK(file->delete_renamed());
    JRE_CHECK(!file->exists());

    java::nio::file::Path* path = java::nio::file::Paths::get(
            s("/tmp"), new std::vector<java::lang::String*>());
    JRE_CHECK_TEXT(path->toString(), "/tmp");

    std::ostringstream captured;
    java::io::PrintStream stream(captured);
    stream.print(42);
    stream.println(s(" ok"));
    JRE_CHECK(captured.str() == "42 ok\n");

    std::vector<int> source{1, 2, 3, 4, 5};
    std::vector<int> destination{0, 0, 0, 0, 0};
    java::lang::System::arraycopy(&source, 0, &destination, 0, 5);
    JRE_CHECK(destination[0] == 1 && destination[4] == 5);
    //overlapping copy must use a snapshot, like System.arraycopy
    java::lang::System::arraycopy(&source, 1, &source, 0, 4);
    JRE_CHECK(source[0] == 2 && source[3] == 5);

    JRE_CHECK(java::lang::System::currentTimeMillis() > 0);
    JRE_CHECK(java::lang::System::nanoTime() != 0);
}
