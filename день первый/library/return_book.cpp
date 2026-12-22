#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

void Library::return_book(int id) {
    if (id < 1 || static_cast<size_t>(id) > books.size()) {
        cout << "Такого номера нет.\n";
        return;
    }
    auto& book = books[id - 1];
    if (book.reader.empty()) {
        cout << "Книга уже в библиотеке.\n";
        return;
    }
    book.reader.clear();
    save();
    cout << "Книга возвращена.\n";
}
