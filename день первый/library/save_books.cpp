#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

void Library::save() const {
    ofstream file("books.tmp");
    for (const auto& b : books)
        file << quoted(b.title) << ' ' << quoted(b.author) << ' '
             << quoted(b.reader) << '\n';
    file.close();
    if (!file) throw runtime_error("Ошибка записи каталога.");
    filesystem::rename("books.tmp", "books.txt");
}
